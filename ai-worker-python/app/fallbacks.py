"""Fallback responses when LLM API key is not configured."""

from app.models import ChapterCommit


def fallback_chapter_content(context_pack: str, chapter_no: int | None) -> dict:
    no = chapter_no or 1
    content = (
        f"# 第 {no} 章 初稿\n\n"
        "林轩站在悬崖边，山风呼啸。他从怀中取出那枚在清晨发现的古老戒指，"
        "指尖触到戒面时，戒指传来一阵温热，仿佛与他灵魂共鸣。\n\n"
        "这是 MVP 的降级占位正文。请在「设置」页面配置 AI API Key，"
        "系统将调用真实大模型生成高质量章节内容。\n\n"
        "## 上下文摘要\n\n"
        f"{context_pack[:400]}...\n"
    )
    return {
        "plan": f"第 {no} 章计划：发现古戒、埋下伏笔、推进主线。",
        "content": content,
        "commit": {
            "chapterNo": no,
            "title": "",
            "summary": "主角发现古老戒指，埋下重大伏笔。",
            "events": [
                {
                    "title": "古戒共鸣",
                    "location": "悬崖边",
                    "eventTime": "清晨",
                    "characters": ["林轩"],
                    "description": "林轩触碰古戒，戒指产生温热反应。",
                    "consequence": "暗示古戒与主角血脉相关，为后续伏笔回收铺垫。",
                }
            ],
            "characterStateUpdates": [],
            "foreshadowingUpdates": [
                {
                    "code": "FS-001",
                    "status": "已强化",
                    "note": "戒指在主角触碰时产生温热反应，暗示其与主角血脉相关。",
                }
            ],
            "plotThreadUpdates": [],
            "newTasks": [],
            "continuityRisks": [],
        },
    }


def fallback_quality_review(content: str) -> dict:
    return {
        "score": 85,
        "summary": "（降级模式）未配置 API Key，返回示例质量审稿结果。",
        "issues": [
            {
                "issueType": "plot_pacing",
                "severity": "medium",
                "location": "开篇",
                "description": "开篇节奏略慢，可适当加快进入主线的速度。",
                "suggestion": "在第二段直接引入冲突或悬念。",
            }
        ],
    }


def fallback_deai_review(content: str) -> dict:
    return {
        "aiFlavorScore": 65,
        "summary": "（降级模式）未配置 API Key，返回示例去 AI 化检测结果。",
        "scores": {
            "clicheScore": 60,
            "explanationScore": 70,
            "rhythmScore": 65,
            "dialogueScore": 68,
            "emotionScore": 62,
        },
        "issues": [
            {
                "issueType": "cliche",
                "severity": "medium",
                "location": "开篇",
                "originalText": "山风呼啸",
                "problem": "环境描写略显套路化。",
                "suggestion": "用更具画面感的细节替代。",
                "revisedText": "山风卷着碎叶擦过崖边，发出细碎的呜咽。",
            }
        ],
    }


def fallback_extract_commit(content: str, chapter_no: int | None) -> ChapterCommit:
    return ChapterCommit(
        chapterNo=chapter_no or 1,
        title="",
        summary="（降级模式）主角与关键道具产生互动，伏笔得到强化。",
        events=[],
        characterStateUpdates=[],
        foreshadowingUpdates=[
            {
                "code": "FS-001",
                "status": "已强化",
                "note": "戒指在主角触碰时产生温热反应。",
            }
        ],
        plotThreadUpdates=[],
        newTasks=[],
        continuityRisks=[],
    )
