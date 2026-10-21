import pymysql
import csv
import sys
import re
import os
from collections import defaultdict

# Configuration
DB_PORT = 52306
DB_USER = 'root'
# Password from export_unsubmitted_students.py: 'lhclxh1008611'
# Password from prompt: 'lhclhx1008611' (Likely a typo in prompt, using file's password)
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

TEST_TABLES = [
    'test31', 'test32', 'test33', 'test34',
    'test41', 'test42', 'test43', 'test44',
    'test51', 'test61',
    'test71', 'test72', 'test73', 'test74', 'test75', 'test76'
]
# Removed duplicate test71 from list

# Define test categories globally
# Primary specific subjects/roles
PRIMARY_SUBJECT_TESTS = ['test31', 'test32', 'test33', 'test34', 'test51']
# Junior specific subjects/roles
JUNIOR_SUBJECT_TESTS = ['test41', 'test42', 'test43', 'test44', 'test61']
# School types (Universal - required for everyone per user request)
SCHOOL_TYPE_TESTS = ['test71', 'test72', 'test73', 'test74', 'test75', 'test76']

SQL_FILE_PATH = '/Users/mac/Documents/java/考试系统、调查问卷（喻老师）/questionnaire/survey_db.sql'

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

def extract_test_names(sql_path):
    """
    Extracts table comments from the SQL file to use as subject names.
    """
    print(f"Extracting test names from {sql_path}...")
    name_map = {}
    if not os.path.exists(sql_path):
        print("SQL file not found, using table names as subjects.")
        return {t: t for t in TEST_TABLES}

    try:
        with open(sql_path, 'r', encoding='utf-8') as f:
            content = f.read()
            
        for test in TEST_TABLES:
            # Pattern to find: CREATE TABLE `testXX` ... ) ... COMMENT='The Comment'
            # We use re.DOTALL to match across lines
            pattern = re.compile(r"CREATE TABLE `" + test + r"`.*?\)\s*ENGINE=InnoDB.*?COMMENT='(.*?)';", re.DOTALL)
            match = pattern.search(content)
            if match:
                name_map[test] = match.group(1)
            else:
                name_map[test] = test
    except Exception as e:
        print(f"Error reading SQL file: {e}")
        return {t: t for t in TEST_TABLES}
        
    return name_map

def fetch_teacher_info():
    """
    Fetches teacher info from the Master IP.
    Returns a dict: {school_number: {'school': ..., 'grade': ...}}
    """
    print(f"Fetching teacher info from master IP {MASTER_IP}...")
    conn = get_connection(MASTER_IP)
    if not conn:
        print("Failed to connect to master DB. Exiting.")
        sys.exit(1)
    
    teachers = {}
    try:
        with conn.cursor() as cursor:
            # Query teacher_infor, added city and distinguish
            sql = "SELECT school, grade, school_number, city, distinguish FROM teacher_infor"
            cursor.execute(sql)
            rows = cursor.fetchall()
            for row in rows:
                s_num = row['school_number']
                if s_num and str(s_num).strip():
                    teachers[s_num] = {
                        'school': row['school'],
                        'grade': row['grade'],
                        'city': row['city'],
                        'distinguish': row['distinguish']
                    }
    finally:
        conn.close()
    
    print(f"Fetched {len(teachers)} teachers/principals.")
    return teachers

def fetch_submissions(ip_list, test_tables, teacher_info):
    """
    Aggregates submission counts.
    Returns a dict: counts[school_number][test_name] = count
    """
    # Initialize structure: school_number -> {test_name: count}
    counts = defaultdict(lambda: defaultdict(int))
    
    # We also need to keep track of who submitted to avoid double counting if checking multiple IPs?
    # The user feedback indicates that multiple submissions from the same username (e.g. generic school account)
    # should be counted as multiple submissions, not just 1 unique user.
    # So we will count TOTAL ROWS (submissions) instead of unique usernames.
    
    for ip in ip_list:
        print(f"Checking IP: {ip}")
        conn = get_connection(ip)
        if not conn:
            continue
            
        try:
            with conn.cursor() as cursor:
                # Check existing tables
                cursor.execute("SHOW TABLES")
                tables = [list(row.values())[0] for row in cursor.fetchall()]
                existing_tables = set(tables)

                for test in test_tables:
                    if test in existing_tables:
                        # Select username to identify school
                        sql = f"SELECT username FROM {test}"
                        cursor.execute(sql)
                        rows = cursor.fetchall()
                        
                        for row in rows:
                            u = row['username']
                            
                            # Validate submission (username exists)
                            if u and str(u).strip():
                                # Check if this user is a known teacher
                                if u in teacher_info:
                                    school = teacher_info[u]['school'] or '未知学校'
                                    grade = teacher_info[u]['grade'] or '未知年级'

                                    # Filter tests based on grade/school type
                                    grade_str = str(grade).strip()
                                    school_str = str(school).strip()
                                    
                                    # Define test categories
                                    # Used global constants
                                    
                                    applicable_tests = []
                                    is_primary = '六年级' in grade_str or '小学' in school_str
                                    is_junior = any(x in grade_str for x in ['七年级', '八年级', '九年级', '初一', '初二', '初三']) or '初中' in school_str
                                    
                                    if is_primary and not is_junior:
                                        applicable_tests = PRIMARY_SUBJECT_TESTS + SCHOOL_TYPE_TESTS
                                    elif is_junior and not is_primary:
                                        applicable_tests = JUNIOR_SUBJECT_TESTS + SCHOOL_TYPE_TESTS
                                    else:
                                        # Fallback for unknown or mixed (e.g. 9-year schools)
                                        applicable_tests = PRIMARY_SUBJECT_TESTS + JUNIOR_SUBJECT_TESTS + SCHOOL_TYPE_TESTS

                                    if test in applicable_tests:
                                        counts[u][test] += 1
        except Exception as e:
            print(f"Error querying {ip}: {e}")
        finally:
            conn.close()
            
    return counts

def main():
    # 1. Get Test Names
    test_names = extract_test_names(SQL_FILE_PATH)
    
    # 2. Fetch Teacher Info
    teacher_info = fetch_teacher_info()
    
    # 3. Fetch Submissions
    counts = fetch_submissions(IP_LIST, TEST_TABLES, teacher_info)
    
    # 4. Write CSV
    # Define outputs
    output_primary = '小学老师_校长统计表.csv'
    output_junior = '初中老师_校长统计表.csv'
    
    # Ensure the directory exists
    output_dir = os.path.dirname(output_primary)
    if output_dir and not os.path.exists(output_dir):
        os.makedirs(output_dir)
        
    print(f"Processing data for reports...")

    primary_rows = []
    junior_rows = []
    
    # Iterate over all known teachers to separate them
    for u, info in teacher_info.items():
        school = info['school'] or '未知学校'
        grade = info['grade'] or '未知年级'
        city_val = info['city'] or ''
        distinguish_val = info['distinguish'] or ''
        
        # Determine Education Level
        grade_str = str(grade).strip()
        school_str = str(school).strip()
        
        education_level = ''
        
        # 1. Prioritize Grade
        # Check for Junior High grades first
        if any(x in grade_str for x in ['七年级', '八年级', '九年级', '初一', '初二', '初三']):
            education_level = '初中'
        # Check for Primary School grades
        elif '六年级' in grade_str or '三年级' in grade_str or '四年级' in grade_str or '五年级' in grade_str:
            education_level = '小学'
        
        # 2. Fallback to School Name if Grade is inconclusive
        if not education_level:
            # If school name contains '初中' or '中学' (Middle School), treat as Junior
            if '初中' in school_str or '中学' in school_str:
                education_level = '初中'
            # If school name contains '小学', treat as Primary
            elif '小学' in school_str:
                education_level = '小学'
            # Handle '九年一贯' (9-year system) if grade is unknown - this is ambiguous
            # but often treated as Junior in administration or split. 
            # If still empty, it remains empty or we can mark as '未知'
        
        if not education_level:
             education_level = '未知'

        row = {
            '市': city_val,
            '区县': distinguish_val,
            '学校账号': u,
            '学校': school,
            '学段': education_level
        }
        
        # Add test counts
        user_counts = counts.get(u, {})
        for t in TEST_TABLES:
            t_name = test_names.get(t, t)
            row[t_name] = user_counts.get(t, 0)
        
        if education_level == '小学':
            primary_rows.append(row)
        elif education_level == '初中':
            junior_rows.append(row)
        # '未知' are skipped for now based on splitting request, or could be logged.
    
    # Function to write a CSV
    def write_csv(filename, rows, relevant_tests):
        print(f"Writing report to {filename}...")
        with open(filename, 'w', newline='', encoding='utf-8-sig') as csvfile:
            base_fieldnames = ['市', '区县', '学校账号', '学校', '学段']
            
            # Sort relevant tests
            sorted_relevant_tests = sorted(relevant_tests)
            test_headers = [test_names.get(t, t) for t in sorted_relevant_tests]
            
            fieldnames = base_fieldnames + test_headers
            
            writer = csv.DictWriter(csvfile, fieldnames=fieldnames, extrasaction='ignore') # ignore extra keys
            writer.writeheader()
            
            # Sort rows
            rows.sort(key=lambda x: (x['市'], x['区县'], x['学校']))
            
            writer.writerows(rows)
            
    # Write Primary
    write_csv(output_primary, primary_rows, PRIMARY_SUBJECT_TESTS + SCHOOL_TYPE_TESTS)
    
    # Write Junior
    write_csv(output_junior, junior_rows, JUNIOR_SUBJECT_TESTS + SCHOOL_TYPE_TESTS)
        
    print("Done.")

if __name__ == "__main__":
    main()
