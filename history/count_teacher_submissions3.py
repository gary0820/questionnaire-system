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
    Returns a dict: counts[school_number][test_table] = count
    """
    # Initialize structure: school_number -> test_table -> count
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
                                    primary_tests = ['test31', 'test32', 'test33', 'test34', 'test51', 'test72', 'test71']
                                    junior_tests = ['test41', 'test42', 'test43', 'test44', 'test61', 'test73']
                                    other_tests = ['test74', 'test75', 'test76']
                                    
                                    applicable_tests = []
                                    is_primary = '六年级' in grade_str or '小学' in school_str
                                    is_junior = any(x in grade_str for x in ['七年级', '八年级', '九年级', '初一', '初二', '初三']) or '初中' in school_str
                                    
                                    if is_primary and not is_junior:
                                        applicable_tests = primary_tests + other_tests
                                    elif is_junior and not is_primary:
                                        applicable_tests = junior_tests + other_tests
                                    else:
                                        # Fallback for unknown or mixed (e.g. 9-year schools)
                                        applicable_tests = primary_tests + junior_tests + other_tests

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
    
    # 4. Group Data and Write CSVs
    print("Processing data for export...")
    
    # 用字典分组数据: (市, 区县) -> [rows]
    grouped_rows = defaultdict(list)
    
    # Generate list of subject names (columns)
    # Map each table in TEST_TABLES to its name
    # Use a list to maintain order
    subject_columns = []
    for t in TEST_TABLES:
        name = test_names.get(t, t)
        if name not in subject_columns:
            subject_columns.append(name)
    
    for u in counts:
        if u in teacher_info:
            school = teacher_info[u]['school'] or '未知学校'
            grade = teacher_info[u]['grade'] or '未知年级'
            # 假设 teacher_info 中的 city 是市，distinguish 是区县
            city_val = teacher_info[u]['city'] or '未知市'
            distinguish_val = teacher_info[u]['distinguish'] or '未知区县'
        else:
            school = '未知学校'
            grade = '未知年级'
            city_val = '未知市'
            distinguish_val = '未知区县'

        row = {
            '市': city_val,
            '区县': distinguish_val,
            '学校账号': u,
            '学校': school,
            '年级': grade,
        }
        
        # Add counts for each subject
        # Note: A teacher might have submissions for multiple tables that map to different subjects
        # We need to iterate over TEST_TABLES to fill in the row
        for t in TEST_TABLES:
            subj_name = test_names.get(t, t)
            # Accumulate count if multiple tables map to same name (unlikely but safe)
            # Actually, DictWriter needs keys matching fieldnames. 
            # If multiple tables map to same subject name, we should sum them up in the row.
            current_val = row.get(subj_name, 0)
            row[subj_name] = current_val + counts[u].get(t, 0)

        grouped_rows[(city_val, distinguish_val)].append(row)
    
    base_dir = '老师'
    if not os.path.exists(base_dir):
        os.makedirs(base_dir)
        
    for (city, district), rows in grouped_rows.items():
        # 清理文件名中的非法字符
        safe_city = str(city).replace('/', '_').replace('\\', '_').strip()
        safe_district = str(district).replace('/', '_').replace('\\', '_').strip()
        
        # 建立目录结构: 老师/市/区县
        # 如果市或区县为空，也创建对应名称的文件夹（如"未知市"）
        if not safe_city: safe_city = "未知市"
        if not safe_district: safe_district = "未知区县"

        target_dir = os.path.join(base_dir, safe_city, safe_district)
        if not os.path.exists(target_dir):
            os.makedirs(target_dir)
            
        output_file = os.path.join(target_dir, f'{safe_district}_统计表.csv')
        print(f"Writing {len(rows)} rows to {output_file}...")
        
        # Sort rows within the file
        rows.sort(key=lambda x: (x['学校'], x['年级']))
        
        with open(output_file, 'w', newline='', encoding='utf-8-sig') as csvfile:
            fieldnames = ['市', '区县', '学校账号', '学校', '年级'] + subject_columns
            writer = csv.DictWriter(csvfile, fieldnames=fieldnames)
            writer.writeheader()
            writer.writerows(rows)
        
    print("Done.")

if __name__ == "__main__":
    main()
