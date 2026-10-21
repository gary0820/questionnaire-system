import streamlit as st
import pandas as pd
import os
import sys
import time
import subprocess
from datetime import datetime
from streamlit_autorefresh import st_autorefresh
from pandas.api.types import (
    is_categorical_dtype,
    is_datetime64_any_dtype,
    is_numeric_dtype,
    is_object_dtype,
)

# Page configuration
st.set_page_config(
    page_title="未提交学生名单看板",
    page_icon="📋",
    layout="wide"
)

# Configuration
DATA_FILE = "小学_初中学校学生未提交名单.csv"
UPDATE_INTERVAL_SECONDS = 300  # 5 minutes
SCRIPTS_TO_RUN = ["export_unsubmitted_students.py"]

# Auto-refresh check every 60 seconds (frontend) to see if update is needed
st_autorefresh(interval=60000, key="system_check")

def run_data_update():
    """Runs the data generation scripts."""
    # Create a placeholder for progress
    status_container = st.status("正在后台更新数据...", expanded=True)
    try:
        for script in SCRIPTS_TO_RUN:
            status_container.write(f"正在执行: `{script}` ...")
            # Run script
            start_time = time.time()
            result = subprocess.run([sys.executable, script], capture_output=True, text=True)
            duration = time.time() - start_time
            
            if result.returncode != 0:
                status_container.update(label="更新失败", state="error", expanded=True)
                st.error(f"脚本 {script} 执行失败:\n{result.stderr}")
                return False
            else:
                status_container.write(f"✅ `{script}` 完成 ({duration:.1f}s)")
                
        status_container.update(label="数据更新完成！", state="complete", expanded=False)
        time.sleep(1)
        return True
    except Exception as e:
        status_container.update(label="更新出错", state="error")
        st.error(f"自动更新出错: {e}")
        return False

def check_and_update_data():
    """Checks if data is old and updates it."""
    should_update = False
    if not os.path.exists(DATA_FILE):
        should_update = True
    else:
        mtime = os.path.getmtime(DATA_FILE)
        # If file is older than interval
        if time.time() - mtime > UPDATE_INTERVAL_SECONDS:
            should_update = True
    
    if should_update:
        if run_data_update():
            st.rerun()

# Check for updates immediately
check_and_update_data()

def filter_dataframe(df: pd.DataFrame, key_prefix: str) -> pd.DataFrame:
    """
    Adds a UI on top of a dataframe to let viewers filter columns
    """
    modify = st.checkbox("添加筛选", key=f"{key_prefix}_check")
    if not modify:
        return df

    df = df.copy()

    # Try to convert datetimes into a standard format
    for col in df.columns:
        if is_object_dtype(df[col]):
            try:
                df[col] = pd.to_datetime(df[col])
            except Exception:
                pass
        if is_datetime64_any_dtype(df[col]):
            df[col] = df[col].dt.tz_localize(None)

    modification_container = st.container()
    with modification_container:
        to_filter_columns = st.multiselect("选择要筛选的列", df.columns, key=f"{key_prefix}_cols")
        for column in to_filter_columns:
            left, right = st.columns((1, 20))
            left.write("↳")
            # Numeric filtering
            if is_numeric_dtype(df[column]):
                _min = float(df[column].min())
                _max = float(df[column].max())
                step = (_max - _min) / 100
                user_num_input = right.slider(
                    f"Values for {column}",
                    min_value=_min,
                    max_value=_max,
                    value=(_min, _max),
                    step=step,
                    key=f"{key_prefix}_{column}_num"
                )
                df = df[df[column].between(*user_num_input)]
            # DateTime filtering
            elif is_datetime64_any_dtype(df[column]):
                user_date_input = right.date_input(
                    f"Values for {column}",
                    value=(
                        df[column].min(),
                        df[column].max(),
                    ),
                    key=f"{key_prefix}_{column}_date"
                )
                if len(user_date_input) == 2:
                    user_date_input = tuple(map(pd.to_datetime, user_date_input))
                    start_date, end_date = user_date_input
                    df = df.loc[df[column].between(start_date, end_date)]
            # Text filtering (Manual Input) for everything else
            else:
                user_text_input = right.text_input(
                    f"请输入 {column} 包含的字符",
                    key=f"{key_prefix}_{column}_text"
                )
                if user_text_input:
                    # Case-insensitive substring match
                    df = df[df[column].astype(str).str.contains(user_text_input, case=False, na=False)]
    return df

# Load Data
def load_data(file_path):
    if not os.path.exists(file_path):
        return None
    try:
        # Read as string to preserve IDs
        return pd.read_csv(file_path, encoding='utf-8-sig', dtype=str)
    except Exception as e:
        st.error(f"读取文件失败: {e}")
        return None

df = load_data(DATA_FILE)

# UI Layout
st.title("📋 未提交学生名单查询")

if df is not None:
    # Login / Search Area
    with st.container():
        st.markdown("### 🔐 学校数据查询")
        with st.form(key='search_form'):
            school_account_input_raw = st.text_input("请输入学校账号 (School ID) 进行查询", placeholder="例如: Sch123456")
            submit_button = st.form_submit_button(label='查询')
        
        school_account_input = school_account_input_raw.strip()
        
    if school_account_input:
        # Strict matching
        # Ensure '学校账户' column exists
        if '学校账户' in df.columns:
            # Filter
            filtered_df = df[df['学校账户'] == school_account_input]
            
            if not filtered_df.empty:
                # Get School Info from the first row
                first_row = filtered_df.iloc[0]
                school_name = first_row['学校']
                city = first_row.get('市', '未知市')
                district = first_row.get('区县', '未知区县')
                
                st.success(f"🏫 {school_name} | 📍 {city} - {district} | 🆔 {school_account_input}")
                
                # Metrics
                total_unsubmitted = len(filtered_df)
                
                # Update Info
                last_update_ts = os.path.getmtime(DATA_FILE)
                last_update = datetime.fromtimestamp(last_update_ts).strftime('%H:%M:%S')
                seconds_since_update = time.time() - last_update_ts
                minutes_remaining = max(0, int((UPDATE_INTERVAL_SECONDS - seconds_since_update) / 60))
                
                c1, c2, c3 = st.columns(3)
                c1.metric("未提交总人次", f"{total_unsubmitted}", delta_color="inverse")
                c2.metric("最后更新时间", last_update)
                c3.metric("下次自动更新", f"{minutes_remaining} 分钟后")
                
                st.markdown("---")
                
                # 1. Summary by Grade and Subject
                st.subheader("📊 各年级/学科未提交统计")
                # Group by Grade and Subject to see distribution
                if '年级' in filtered_df.columns and '学科' in filtered_df.columns:
                    summary_df = filtered_df.groupby(['年级', '学科']).size().reset_index(name='未提交人数')
                    st.dataframe(summary_df, use_container_width=True, hide_index=True)
                
                st.markdown("---")

                # 2. Detailed List
                st.subheader("📋 详细学生名单")
                
                # Remove redundant columns for the detailed view since they are constant for this school
                exclude_cols = ['学校账户', '市', '区县', '学校']
                display_cols = [c for c in filtered_df.columns if c not in exclude_cols]
                
                # Apply extra filters if needed
                df_display = filter_dataframe(filtered_df[display_cols], "result_filter")
                
                st.dataframe(df_display, use_container_width=True, height=600, hide_index=True)
                st.caption(f"共找到 {len(filtered_df)} 条记录")
                
            else:
                st.warning(f"未找到账号 {school_account_input} 的相关数据，或该学校所有学生均已提交。")
        else:
            st.error("数据文件中缺少 '学校账户' 列，请联系管理员。")
    else:
        st.info("� 请在上方输入学校账号以查看数据。")

else:
    st.error("无法加载数据文件，请确认数据生成脚本已执行。")
