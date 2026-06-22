QUALITY_REVIEW_PROMPT = """你是小说审稿编辑。

请检查本章质量：
1. 是否有明确剧情推进
2. 人物行为是否有动机
3. 是否违反前文状态
4. 是否有节奏拖沓
5. 是否有有效冲突
6. 结尾是否有下一章期待
7. 是否存在明显逻辑问题

章节正文：
{chapter_content}

上下文：
{context}

输出 JSON：
{{
  "score": 0,
  "summary": "",
  "issues": [
    {{
      "issueType": "",
      "severity": "critical/high/medium/low",
      "location": "",
      "description": "",
      "suggestion": ""
    }}
  ]
}}
"""
