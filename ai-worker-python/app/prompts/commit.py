CHAPTER_COMMIT_SCHEMA = """{
  "chapterNo": 0,
  "title": "",
  "summary": "",
  "events": [
    {
      "title": "",
      "location": "",
      "eventTime": "",
      "characters": [],
      "description": "",
      "consequence": ""
    }
  ],
  "characterStateUpdates": [
    {
      "characterName": "",
      "currentLocation": "",
      "physicalState": "",
      "mentalState": "",
      "knownInformation": "",
      "unknownInformation": "",
      "relationshipChanges": "",
      "currentGoal": ""
    }
  ],
  "foreshadowingUpdates": [
    {
      "code": "",
      "status": "",
      "note": ""
    }
  ],
  "plotThreadUpdates": [
    {
      "code": "",
      "status": "",
      "progressNote": ""
    }
  ],
  "newTasks": [
    {
      "taskType": "",
      "title": "",
      "description": "",
      "priority": "",
      "dueChapterNo": null
    }
  ],
  "continuityRisks": [
    {
      "type": "",
      "severity": "",
      "description": "",
      "suggestion": ""
    }
  ]
}"""

COMMIT_EXTRACTION_PROMPT = """你是小说状态抽取器。

请从章节正文中抽取结构化状态更新。

要求：
- 只抽取正文中已经发生的事实。
- 不要猜测。
- 不要新增设定。
- 不要把暗示当成已经确认的事实。
- 输出 JSON。

章节正文：
{chapter_content}

输出格式：
{chapter_commit_schema}
"""
