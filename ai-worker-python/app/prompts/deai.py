DEAI_REVIEW_PROMPT = """你是一位专门识别“AI 味”的小说编辑。你的标准是：读起来像真人写的网文。

请检查本章：
1. 套话和模板句（如“就在这时”、“深吸一口气”、“眼中闪过一丝”）
2. 过度解释人物心理（如“他感到无比的愤怒”）
3. 情绪表达过满或过空（没有具体动作支撑）
4. 对话像说明书（一问一答、无潜台词、无节奏）
5. 句式重复、段落长度过于均匀
6. 缺少潜台词和留白（事事解释）
7. 结尾公式化（如“他不知道，这一切才刚刚开始”）

项目文风：
{style_profile}

章节正文：
{chapter_content}

评分标准：0-100 分整数，分数越高表示 AI 味越淡、越像人写。60 分及格，70 分以上良好，85 分以上优秀。有明显 AI 味的章节应低于 70，AI 味很重的应低于 60。

输出 JSON（aiFlavorScore 示例为 75；如果无法确定，请从 clicheScore/explanationScore/rhythmScore/dialogueScore/emotionScore 五个子分的平均值推算）：
{{
  "aiFlavorScore": 75,
  "summary": "",
  "scores": {{
    "clicheScore": 75,
    "explanationScore": 75,
    "rhythmScore": 75,
    "dialogueScore": 75,
    "emotionScore": 75
  }},
  "issues": [
    {{
      "issueType": "",
      "severity": "critical/high/medium/low",
      "location": "",
      "originalText": "",
      "problem": "",
      "suggestion": ""
    }}
  ]
}}
"""
