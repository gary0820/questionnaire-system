import os
import pymysql
import csv
import sys
from collections import defaultdict

# Configuration
DB_PORT = 52306
DB_USER = 'root'
DB_PASSWORD = 'lhclxh1008611'
DB_NAME = 'survey_db'

MASTER_IP = '129.211.182.160'

IP_LIST = [
    '146.56.205.44',
    '118.195.137.14',
    '1.13.194.198',
    '146.56.227.209',
    '119.45.171.194',
    '175.27.131.173',
    '119.45.132.41',
    '119.45.168.126',
    '1.13.6.86',
    '119.45.253.42',
    '129.211.182.160',
    '118.195.198.147',
    '119.45.254.66',
    '109.244.159.86',
    '119.45.167.110',
    '118.195.148.125',
    '119.45.171.198',
    '146.56.202.19',
    '118.195.153.175',
    '1.13.181.101',
    '146.56.201.245',
    '146.56.200.188',
    '175.27.145.253'
]

TEST_TABLES = ['test11', 'test12', 'test21', 'test22']

TEST_NAME_MAP = {
    'test11': '小学生问卷',
    'test12': '小学生心理/体育问卷',
    'test21': '初中生问卷',
    'test22': '初中生心理体育问卷'
}

def get_connection(ip):
    try:
        return pymysql.connect(
            host=ip,
            port=DB_PORT,
            user=DB_USER,
            password=DB_PASSWORD,
            database=DB_NAME,
            charset='utf8mb4',
            cursorclass=pymysql.cursors.DictCursor,
            connect_timeout=5
        )
    except Exception as e:
        print(f"Error connecting to {ip}: {e}")
        return None

def fetch_students():
    print(f"Fetching students from master IP {MASTER_IP}...")
    conn = get_connection(MASTER_IP)
    if not conn:
        print("Failed to connect to master DB. Exiting.")
        sys.exit(1)
    
    students = {}
    try:
        with conn.cursor() as cursor:
            # Added city and area to query (area -> 市, city -> 区县 based on user_info schema)
            sql = "SELECT username, school, grade, schoolId, city, area FROM user_info"
            cursor.execute(sql)
            rows = cursor.fetchall()
            for row in rows:
                username = row['username']
                if username:
                    students[username] = {
                        'school': row['school'],
                        'grade': row['grade'],
                        'schoolId': row['schoolId'],
                        'city': row['city'], # District
                        'area': row['area']  # City
                    }
    finally:
        conn.close()
    
    print(f"Fetched {len(students)} students.")
    return students

def fetch_submissions(ip_list, test_tables):
    submissions = defaultdict(set) # {test_name: set(usernames)}
    
    for ip in ip_list:
        print(f"Checking IP: {ip}")
        conn = get_connection(ip)
        if not conn:
            continue
            
        try:
            with conn.cursor() as cursor:
                # Get tables in this DB to verify existence
                cursor.execute("SHOW TABLES")
                tables = [list(row.values())[0] for row in cursor.fetchall()]
                existing_tables = set(tables)

                for test in test_tables:
                    if test in existing_tables:
                        # Logic update:
                        # 1. Check submit_count = 1
                        # 2. Check username is not null and not empty
                        sql = f"SELECT username, submit_count FROM {test}"
                        cursor.execute(sql)
                        rows = cursor.fetchall()
                        count = 0
                        for row in rows:
                            u = row['username']
                            s_count = row['submit_count']
                            
                            # Validate username (not None, not empty string)
                            if u and str(u).strip():
                                # Validate submission status
                                try:
                                    if s_count is not None and int(s_count) >= 1:
                                        submissions[test].add(u)
                                        count += 1
                                except (ValueError, TypeError):
                                    pass
                        print(f"  {test}: Found {count} submissions (submit_count>=1)")
                    else:
                        print(f"  {test}: Table not found on {ip}")
        except Exception as e:
            print(f"Error querying {ip}: {e}")
        finally:
            conn.close()
            
    return submissions

def main():
    # 1. Fetch Students
    students = fetch_students()
    
    # 2. Fetch Submissions from all IPs
    submissions = fetch_submissions(IP_LIST, TEST_TABLES)
    
    # 3. Aggregate
    # Key: (city_name, district_name, school, school_id, grade, subject)
    # Value: {'submitted': 0, 'unsubmitted': 0}
    stats = defaultdict(lambda: {'submitted': 0, 'unsubmitted': 0})
    
    print("Aggregating statistics...")
    for username, info in students.items():
        school = info['school']
        grade = info['grade']
        school_id = info['schoolId']
        # Map DB columns to logical names
        # In user_info: area -> 市, city -> 区县
        city_name = info['area'] 
        district_name = info['city']
        
        # If fields are missing, label as 'Unknown'
        if not school: school = '未知学校'
        if not grade: grade = '未知年级'
        if not school_id: school_id = ''
        if not city_name: city_name = '未知市'
        if not district_name: district_name = '未知区县'
        
        # Determine applicable tests based on grade
        applicable_tests = []
        grade_str = str(grade).strip()
        
        if '六年级' in grade_str:
            applicable_tests = ['test11', 'test12']
        elif any(x in grade_str for x in ['七年级', '八年级', '九年级', '初一', '初二', '初三']):
            applicable_tests = ['test21', 'test22']
            
        for test in applicable_tests:
            # Key now includes city and district
            key = (city_name, district_name, school, school_id, grade, test)
            if username in submissions[test]:
                stats[key]['submitted'] += 1
            else:
                stats[key]['unsubmitted'] += 1
                
    # 4. Group by (city, district) and Write CSVs
    print("Grouping data and writing results...")
    
    # Structure: grouped_data[(city, district)] = [rows]
    grouped_data = defaultdict(list)
    
    sorted_keys = sorted(stats.keys())
    
    for key in sorted_keys:
        city, district, school, school_id, grade, test = key
        data = stats[key]
        
        # Filter condition: Submitted < 2 AND Unsubmitted > 10
        if data['submitted'] < 2 and data['unsubmitted'] > 10:
            # Use mapped name if available, else original test name
            subject_name = TEST_NAME_MAP.get(test, test)
            
            row = {
                '市': city,
                '区县': district,
                '学校': school,
                '学校ID': school_id,
                '年级': grade,
                '学科': subject_name,
                '已提交': data['submitted'],
                '未提交': data['unsubmitted']
            }
            grouped_data[(city, district)].append(row)
            
    base_dir = '学生填答统计'
    if not os.path.exists(base_dir):
        os.makedirs(base_dir)
        
    for (city, district), rows in grouped_data.items():
        if not rows:
            continue
            
        # Clean filenames
        safe_city = str(city).replace('/', '_').replace('\\', '_').strip()
        safe_district = str(district).replace('/', '_').replace('\\', '_').strip()
        
        if not safe_city: safe_city = "未知市"
        if not safe_district: safe_district = "未知区县"

        # Create directory structure: 学生填答统计/市/区县
        target_dir = os.path.join(base_dir, safe_city, safe_district)
        if not os.path.exists(target_dir):
            os.makedirs(target_dir)
            
        output_file = os.path.join(target_dir, f'{safe_district}_学生填答统计.csv')
        print(f"Writing {len(rows)} rows to {output_file}...")
        
        with open(output_file, 'w', newline='', encoding='utf-8-sig') as csvfile:
            fieldnames = ['市', '区县', '学校', '学校ID', '年级', '学科', '已提交', '未提交']
            writer = csv.DictWriter(csvfile, fieldnames=fieldnames)
            
            writer.writeheader()
            writer.writerows(rows)

    print("Done.")

if __name__ == "__main__":
    main()
