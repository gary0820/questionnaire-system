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
            # Added city and area to the query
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
                        'city': row['city'],
                        'area': row['area']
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
                tables = [row.values() for row in cursor.fetchall()]
                existing_tables = set()
                for t_row in tables:
                    for t in t_row:
                        existing_tables.add(t)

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
    # Key: (city, area, school, school_id, education_level, grade)
    # Value: {test_name: {'submitted': 0, 'unsubmitted': 0}}
    stats = defaultdict(lambda: defaultdict(lambda: {'submitted': 0, 'unsubmitted': 0}))
    
    print("Aggregating statistics...")
    for username, info in students.items():
        school = info['school']
        grade = info['grade']
        school_id = info['schoolId']
        city = info['city']
        area = info['area']
        
        # If fields are missing, label as Unknown or empty
        if not school: school = '未知学校'
        if not grade: grade = '未知年级'
        if not school_id: school_id = ''
        if not city: city = ''
        if not area: area = ''
        
        # Determine applicable tests and education level based on grade
        applicable_tests = []
        education_level = ''
        grade_str = str(grade).strip()
        
        if '六年级' in grade_str:
            applicable_tests = ['test11', 'test12']
            education_level = '小学'
        elif any(x in grade_str for x in ['七年级', '八年级', '九年级', '初一', '初二', '初三']):
            applicable_tests = ['test21', 'test22']
            education_level = '初中'
            
        if not applicable_tests:
            continue

        key = (city, area, school, school_id, education_level, grade)
            
        for test in applicable_tests:
            if username in submissions[test]:
                stats[key][test]['submitted'] += 1
            else:
                stats[key][test]['unsubmitted'] += 1
                
    # 4. Write CSV
    # output_file = '小学_初中学校学生填答数据总表.csv'
    # print(f"Writing results to {output_file}...")
    
    # Sort keys for consistent output
    sorted_keys = sorted(stats.keys())
    
    # Define tests for each level
    primary_tests = ['test11', 'test12']
    junior_tests = ['test21', 'test22']
    
    # Separate data
    primary_rows = []
    junior_rows = []
    
    for key in sorted_keys:
        city, area, school, school_id, education_level, grade = key
        data = stats[key]
        
        row_base = {
            '市': city,
            '区县': area,
            '学校': school,
            '学校ID': school_id,
            '学段': education_level,
            '年级': grade
        }
        
        if education_level == '小学':
            for test in primary_tests:
                subject_name = TEST_NAME_MAP.get(test, test)
                row_base[f"{subject_name}_已提交"] = data[test]['submitted']
                row_base[f"{subject_name}_未提交"] = data[test]['unsubmitted']
            primary_rows.append(row_base)
            
        elif education_level == '初中':
            for test in junior_tests:
                subject_name = TEST_NAME_MAP.get(test, test)
                row_base[f"{subject_name}_已提交"] = data[test]['submitted']
                row_base[f"{subject_name}_未提交"] = data[test]['unsubmitted']
            junior_rows.append(row_base)

    # Helper function to write CSV
    def write_stats_csv(filename, rows, test_list):
        if not rows:
            print(f"No data for {filename}, skipping.")
            return

        print(f"Writing results to {filename}...")
        base_fieldnames = ['市', '区县', '学校', '学校ID', '学段', '年级']
        test_fieldnames = []
        for test in test_list:
            subject_name = TEST_NAME_MAP.get(test, test)
            test_fieldnames.append(f"{subject_name}_已提交")
            test_fieldnames.append(f"{subject_name}_未提交")
        
        fieldnames = base_fieldnames + test_fieldnames
        
        with open(filename, 'w', newline='', encoding='utf-8-sig') as csvfile:
            writer = csv.DictWriter(csvfile, fieldnames=fieldnames)
            writer.writeheader()
            writer.writerows(rows)

    # Write files
    write_stats_csv('小学学校学生填答数据总表.csv', primary_rows, primary_tests)
    write_stats_csv('初中学校学生填答数据总表.csv', junior_rows, junior_tests)
            
    print("Done.")

if __name__ == "__main__":
    main()
