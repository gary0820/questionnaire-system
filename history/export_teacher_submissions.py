import pymysql
import csv
import sys
import re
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

TEST_TABLES = [
    'test31', 'test32', 'test33', 'test34',
    'test41', 'test42', 'test43', 'test44',
    'test51', 'test61',
    'test71', 'test72', 'test73', 'test74', 'test75', 'test76'
]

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
            connect_timeout=10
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
    Returns a dict: {school_number: {'school': ..., 'grade': ..., 'city': ..., 'distinguish': ...}}
    """
    print(f"Fetching teacher info from master IP {MASTER_IP}...")
    conn = get_connection(MASTER_IP)
    if not conn:
        print("Failed to connect to master DB. Exiting.")
        sys.exit(1)
    
    teachers = {}
    try:
        with conn.cursor() as cursor:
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

def export_table_data(test_name, table_comment, teacher_info):
    """
    Exports data for a single test table across all IPs.
    """
    print(f"\nProcessing {test_name} ({table_comment})...")
    
    all_rows = []
    columns_order = []
    
    # We need to know the columns. We'll pick them up from the first successful query.
    # But we should ensure we get all question columns.
    
    for ip in IP_LIST:
        # print(f"  Checking IP: {ip}")
        conn = get_connection(ip)
        if not conn:
            continue
            
        try:
            with conn.cursor() as cursor:
                # Check if table exists
                cursor.execute("SHOW TABLES LIKE %s", (test_name,))
                if not cursor.fetchone():
                    continue

                # 1. Get usernames in this table
                cursor.execute(f"SELECT username FROM {test_name}")
                table_users = [row['username'] for row in cursor.fetchall()]
                
                # 2. Filter for teachers
                target_users = [u for u in table_users if u in teacher_info]
                
                if not target_users:
                    continue
                    
                # 3. Fetch full data for these teachers
                # Construct query with IN clause
                # If list is too large, split chunks (e.g. 1000 at a time)
                chunk_size = 1000
                for i in range(0, len(target_users), chunk_size):
                    batch = target_users[i:i+chunk_size]
                    format_strings = ','.join(['%s'] * len(batch))
                    sql = f"SELECT * FROM {test_name} WHERE username IN ({format_strings})"
                    cursor.execute(sql, tuple(batch))
                    
                    batch_rows = cursor.fetchall()
                    
                    # Update columns if not set
                    if not columns_order and batch_rows:
                        # Get keys from the first row
                        # Sort keys: username, submit_count, questions..., update_time
                        keys = list(batch_rows[0].keys())
                        
                        # Custom sort order
                        def sort_key(k):
                            if k == 'username': return (0, k)
                            if k == 'submit_count': return (1, k)
                            if k.startswith('question'):
                                # Extract number
                                match = re.match(r'question(\d+)(_text)?', k)
                                if match:
                                    num = int(match.group(1))
                                    is_text = 1 if match.group(2) else 0
                                    return (2, num, is_text)
                            if k == 'update_time': return (3, k)
                            return (4, k)
                            
                        columns_order = sorted(keys, key=sort_key)

                    all_rows.extend(batch_rows)
                    
        except Exception as e:
            print(f"  Error querying {ip}: {e}")
        finally:
            conn.close()
            
    if not all_rows:
        print(f"  No teacher submissions found for {test_name}.")
        return

    # Write to CSV
    # Sanitize filename
    safe_comment = re.sub(r'[\\/*?:"<>|]', '_', table_comment)
    filename = f"老师填答_{safe_comment}.csv"
    
    # Prepare header: City, District, School, Grade, [Table Columns]
    # Map teacher info to rows
    
    # We want these to be first
    header_prefix = ['市', '区县', '学校', '年级']
    
    # Map table columns to meaningful headers if possible? 
    # For now, keep original column names (question1, etc.)
    
    final_rows = []
    for row in all_rows:
        u = row.get('username')
        info = teacher_info.get(u, {})
        
        new_row = {
            '市': info.get('city', ''),
            '区县': info.get('distinguish', ''),
            '学校': info.get('school', ''),
            '年级': info.get('grade', ''),
        }
        # Add table data
        new_row.update(row)
        final_rows.append(new_row)
        
    # Write
    print(f"  Writing {len(final_rows)} rows to {filename}...")
    
    # Full field list
    fieldnames = header_prefix + columns_order
    
    try:
        with open(filename, 'w', newline='', encoding='utf-8-sig') as csvfile:
            writer = csv.DictWriter(csvfile, fieldnames=fieldnames, extrasaction='ignore')
            writer.writeheader()
            writer.writerows(final_rows)
    except Exception as e:
        print(f"  Error writing file {filename}: {e}")


def main():
    # 1. Get Test Names
    test_names = extract_test_names(SQL_FILE_PATH)
    
    # 2. Fetch Teacher Info
    teacher_info = fetch_teacher_info()
    
    # 3. Iterate and Export
    for test_table in TEST_TABLES:
        comment = test_names.get(test_table, test_table)
        export_table_data(test_table, comment, teacher_info)

    print("\nAll done.")

if __name__ == "__main__":
    main()
