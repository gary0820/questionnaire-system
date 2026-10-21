import pymysql
import csv
import sys
import os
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
            # Added student_name, school_number, city, area to the query
            sql = "SELECT username, student_name, school, grade, schoolId, school_number, city, area FROM user_info"
            cursor.execute(sql)
            rows = cursor.fetchall()
            for row in rows:
                username = row['username']
                if username and str(username).strip():
                    students[username] = {
                        'student_name': row['student_name'],
                        'school': row['school'],
                        'grade': row['grade'],
                        'schoolId': row.get('schoolId'),
                        'school_number': row.get('school_number'),
                        'city': row.get('city'),
                        'area': row.get('area')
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
                        sql = f"SELECT username, submit_count FROM {test}"
                        cursor.execute(sql)
                        rows = cursor.fetchall()
                        count = 0
                        for row in rows:
                            u = row['username']
                            s_count = row['submit_count']
                            
                            # Validate username (not None, not empty string)
                            if u and str(u).strip():
                                # Check for valid submission (>= 1)
                                # Original logic only checked for '1', causing issues if count > 1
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

def export_split_csvs(rows):
    """
    Exports rows to separate CSV files organized by City -> District -> School.
    Structure: root_dir/City/District/School.csv
    """
    base_dir = '未提交名单_按学校归档'
    print(f"Starting split export to '{base_dir}'...")
    
    # Group by (市, 区县, 学校)
    school_groups = defaultdict(list)
    for row in rows:
        city = row['市']
        if not city:
            city = '未知市'
            
        district = row['区县']
        if not district:
            district = '未知区县'
            
        school = row['学校']
        if not school:
            school = '未知学校'
            
        key = (city, district, school)
        school_groups[key].append(row)
        
    print(f"Identified {len(school_groups)} unique schools for export.")
    
    for (city, district, school), school_rows in school_groups.items():
        # Construct directory path
        # Replace potentially harmful characters in directory names
        safe_city = city.replace('/', '_').replace('\\', '_')
        safe_district = district.replace('/', '_').replace('\\', '_')
        
        dir_path = os.path.join(base_dir, safe_city, safe_district)
        if not os.path.exists(dir_path):
            os.makedirs(dir_path)
            
        # Construct file path
        safe_school = school.replace('/', '_').replace('\\', '_')
        file_path = os.path.join(dir_path, f"{safe_school}.csv")
        
        try:
            with open(file_path, 'w', newline='', encoding='utf-8-sig') as csvfile:
                fieldnames = ['市', '区县', '学校', '学校账户', '年级', '学科', '考号', '姓名']
                writer = csv.DictWriter(csvfile, fieldnames=fieldnames)
                writer.writeheader()
                writer.writerows(school_rows)
        except Exception as e:
            print(f"Error writing to {file_path}: {e}")
            
    print(f"Split export completed. Files are in '{base_dir}'.")

def main():
    # 1. Fetch Students
    students = fetch_students()
    
    # 2. Fetch Submissions from all IPs
    submissions = fetch_submissions(IP_LIST, TEST_TABLES)
    
    # 3. Identify Unsubmitted Students and Write to CSV
    output_file = '小学_初中学校学生未提交名单.csv'
    print(f"Generating unsubmitted report to {output_file}...")
    
    with open(output_file, 'w', newline='', encoding='utf-8-sig') as csvfile:
        fieldnames = ['市', '区县', '学校', '学校账户', '年级', '学科', '考号', '姓名']
        writer = csv.DictWriter(csvfile, fieldnames=fieldnames)
        writer.writeheader()
        
        # We want to output ordered by School, Grade, Subject
        # But iterating through students first is easier for logic, then we can sort?
        # Given 260k students, sorting might be heavy but manageable in memory.
        # Let's collect rows first.
        
        rows = []
        
        for username, info in students.items():
            school = info['school'] or '未知学校'
            # schoolId = info.get('schoolId') or '' # Deprecated
            school_number = info.get('school_number') or ''
            
            # User Mapping: City -> 区县, Area -> 市
            city_val = info.get('city') or '' # Mapped to 区县
            area_val = info.get('area') or '' # Mapped to 市
            
            grade = info['grade'] or '未知年级'
            student_name = info['student_name'] or ''
            
            # Determine applicable tests based on grade
            applicable_tests = []
            grade_str = str(grade).strip()
            
            if '六年级' in grade_str:
                applicable_tests = ['test11', 'test12']
            elif any(x in grade_str for x in ['七年级', '八年级', '九年级', '初一', '初二', '初三']):
                applicable_tests = ['test21', 'test22']

            for test in applicable_tests:
                # If student is NOT in submissions for this test
                if username not in submissions[test]:
                    subject_name = TEST_NAME_MAP.get(test, test)
                    rows.append({
                        '市': area_val,
                        '区县': city_val,
                        '学校': school,
                        '学校账户': school_number,
                        '年级': grade,
                        '学科': subject_name,
                        '考号': username,
                        '姓名': student_name
                    })
        
        # Filter: Only keep schools with > 10 unsubmitted records (total across subjects)
        print("Filtering schools with <= 10 unsubmitted records...")
        
        school_unsubmitted_count = defaultdict(int)
        for r in rows:
            school_unsubmitted_count[r['学校']] += 1
            
        initial_count = len(rows)
        rows = [r for r in rows if school_unsubmitted_count[r['学校']] > 10]
        print(f"Filtered rows: {initial_count} -> {len(rows)} (Removed schools with <= 10 unsubmitted)")

        print(f"Sorting {len(rows)} rows...")
        # Sort by Area(市), City(区县), School, Grade, Subject, then Username
        rows.sort(key=lambda x: (x['市'], x['区县'], x['学校'], x['年级'], x['学科'], x['考号']))
        
        print("Writing to file...")
        writer.writerows(rows)
            
    # 4. Export Split CSVs
    export_split_csvs(rows)

    print("Done.")

if __name__ == "__main__":
    main()
