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
    'test12': '小学生心理_体育问卷',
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

def export_answers(students_info):
    for test_table in TEST_TABLES:
        test_name = TEST_NAME_MAP.get(test_table, test_table)
        output_file = f"{test_name}_answers.csv"
        print(f"Processing {test_table} -> {output_file}...")
        
        all_answers = {} # username -> row_dict
        columns = []
        
        for ip in IP_LIST:
            print(f"  Checking IP: {ip}")
            conn = get_connection(ip)
            if not conn:
                continue
                
            try:
                with conn.cursor() as cursor:
                    # Check if table exists
                    cursor.execute(f"SHOW TABLES LIKE '{test_table}'")
                    if not cursor.fetchone():
                        # print(f"    Table {test_table} not found on {ip}")
                        continue
                    
                    # Fetch all data
                    sql = f"SELECT * FROM {test_table}"
                    cursor.execute(sql)
                    rows = cursor.fetchall()
                    
                    if not rows:
                        continue
                        
                    # Get columns from the first valid query if not already set
                    if not columns and cursor.description:
                        columns = [col[0] for col in cursor.description]
                    
                    for row in rows:
                        username = row.get('username')
                        if not username:
                            continue
                        
                        # Logic to keep the "best" submission
                        # Here we assume higher submit_count is better, or just latest update
                        # But without update_time in all tables (test11 has it), we rely on submit_count
                        
                        current_submit_count = row.get('submit_count', 0)
                        if current_submit_count is None: current_submit_count = 0
                        
                        if username in all_answers:
                            existing_row = all_answers[username]
                            existing_submit_count = existing_row.get('submit_count', 0)
                            if existing_submit_count is None: existing_submit_count = 0
                            
                            if int(current_submit_count) > int(existing_submit_count):
                                all_answers[username] = row
                        else:
                            all_answers[username] = row
                            
            except Exception as e:
                print(f"    Error querying {ip}: {e}")
            finally:
                conn.close()
        
        if not all_answers:
            print(f"  No data found for {test_table}")
            continue
            
        print(f"  Found {len(all_answers)} unique student records for {test_table}. Writing to CSV...")
        
        # Prepare CSV headers
        # We want Student Info first, then Table Columns
        student_info_headers = ['city', 'area', 'school', 'schoolId', 'grade']
        # Remove username from table columns if it exists there, to avoid duplicate
        table_columns = [c for c in columns if c != 'username']
        final_headers = ['username'] + student_info_headers + table_columns
        
        with open(output_file, 'w', newline='', encoding='utf-8-sig') as csvfile:
            writer = csv.DictWriter(csvfile, fieldnames=final_headers)
            writer.writeheader()
            
            for username, row_data in all_answers.items():
                # Get student info
                s_info = students_info.get(username, {})
                
                # Construct the final row
                out_row = {
                    'username': username,
                    'city': s_info.get('city', ''),
                    'area': s_info.get('area', ''),
                    'school': s_info.get('school', ''),
                    'schoolId': s_info.get('schoolId', ''),
                    'grade': s_info.get('grade', '')
                }
                
                # Add table data
                for col in table_columns:
                    out_row[col] = row_data.get(col, '')
                    
                writer.writerow(out_row)
        
        print(f"  Finished writing {output_file}")

def main():
    # 1. Fetch Students
    students = fetch_students()
    
    # 2. Export Answers
    export_answers(students)
    
    print("All exports completed.")

if __name__ == "__main__":
    main()
