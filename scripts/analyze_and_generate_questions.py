#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
分析数据库中已有的答卷数据，并生成对应的题目插入脚本
"""

import pymysql
import json
import os
from collections import defaultdict

# 数据库连接配置
DB_CONFIG = {
    'host': 'localhost',
    'user': 'root',
    'password': os.getenv('DB_PASSWORD', ''),
    'charset': 'utf8mb4'
}

def connect_db(database):
    """连接数据库"""
    return pymysql.connect(**DB_CONFIG, database=database)

def analyze_answers():
    """分析已有的答卷数据"""
    conn = connect_db('survey_exam')
    cursor = conn.cursor(pymysql.cursors.DictCursor)

    cursor.execute("SELECT id, user_id, questionnaire_id, answers FROM answer")
    answers = cursor.fetchall()

    cursor.close()
    conn.close()

    print(f"找到 {len(answers)} 条答卷记录")

    # 按问卷ID分组
    answers_by_questionnaire = defaultdict(list)
    for answer in answers:
        qid = answer['questionnaire_id']
        answers_by_questionnaire[qid].append(answer)

    return answers, answers_by_questionnaire

def get_questionnaires():
    """获取所有问卷"""
    conn = connect_db('survey_question')
    cursor = conn.cursor(pymysql.cursors.DictCursor)

    cursor.execute("SELECT id, name FROM questionnaire")
    questionnaires = cursor.fetchall()

    cursor.close()
    conn.close()

    return {q['id']: q['name'] for q in questionnaires}

def get_existing_questions():
    """获取已有的题目"""
    conn = connect_db('survey_question')
    cursor = conn.cursor(pymysql.cursors.DictCursor)

    cursor.execute("SELECT id, questionnaire_id, order_no, q_no, title FROM question")
    questions = cursor.fetchall()

    cursor.close()
    conn.close()

    questions_by_q = defaultdict(list)
    for q in questions:
        questions_by_q[q['questionnaire_id']].append(q)

    return questions_by_q

def main():
    print("=" * 80)
    print("数据库答卷分析报告")
    print("=" * 80)

    # 获取问卷列表
    questionnaires = get_questionnaires()
    print(f"\n共有 {len(questionnaires)} 份问卷：")
    for qid, name in sorted(questionnaires.items()):
        print(f"  [{qid}] {name}")

    # 分析答卷
    print("\n" + "=" * 80)
    answers, answers_by_q = analyze_answers()

    if not answers:
        print("\n数据库中没有答卷数据")
        return

    print(f"\n答卷分布：")
    for qid in sorted(answers_by_q.keys()):
        count = len(answers_by_q[qid])
        q_name = questionnaires.get(qid, f"未知问卷{qid}")
        print(f"  问卷 [{qid}] {q_name}: {count} 条答卷")

    # 获取已有题目
    existing_questions = get_existing_questions()
    print(f"\n已有题目分布：")
    for qid in sorted(set(list(answers_by_q.keys()) + list(existing_questions.keys()))):
        q_name = questionnaires.get(qid, f"未知问卷{qid}")
        q_count = len(existing_questions.get(qid, []))
        a_count = len(answers_by_q.get(qid, []))
        print(f"  问卷 [{qid}] {q_name}: {q_count} 道题目, {a_count} 条答卷")

    # 详细分析每条答卷
    print("\n" + "=" * 80)
    print("答卷详细内容：")
    print("=" * 80)

    for answer in answers:
        print(f"\n答卷ID: {answer['id']}")
        print(f"用户ID: {answer['user_id']}")
        print(f"问卷ID: {answer['questionnaire_id']} - {questionnaires.get(answer['questionnaire_id'], '未知')}")

        try:
            answers_json = json.loads(answer['answers'])
            print(f"答题数: {len(answers_json)}")
            print("答题内容：")
            for item in answers_json:
                q_id = item.get('questionId')
                value = item.get('value')
                print(f"  - 题目ID {q_id}: {value}")
        except Exception as e:
            print(f"  解析失败: {e}")

    print("\n" + "=" * 80)
    print("分析完成")
    print("=" * 80)

if __name__ == '__main__':
    main()
