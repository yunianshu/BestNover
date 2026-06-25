"""大纲生成 prompt(Phase 1A)。移植自 Node outliner.py,去掉伏笔台账指令(留 1B)。"""

OUTLINE_GENERATION_PROMPT = """你是资深长篇网络小说的结构编辑。请根据世界观、角色和前章摘要,为指定章节生成结构完整的大纲。

## 项目设定
{context}

## 前序大纲摘要(用于承接,不得重复)
{prev_summaries}

## 本章生成要求
- 第 {chapter_no} 章
- 生成具体、可执行的剧情大纲,不是抽象描述
- 必须承接前章,为后章铺垫

## 【最高优先级】本章结构节拍(必须严格遵守)
{beat_instruction}
story_beat 字段必须填上述指定值,不得自由发挥,不得全书写成 midpoint。
全卷节奏必须起伏:catalyst(开端)→ 上升期(rising_action/fun_and_games/bad_guys_close_in 周期性起伏,禁止连续多章同节拍)→midpoint(中点转折,仅1-2章)→all_is_lost(至暗时刻)→finale(终局)。

请输出严格 JSON(不要 markdown 代码块,不要解释文字):
{{
  "title": "章节标题",
  "summary": "150字内的具体剧情摘要,必须含主角行动和冲突结果",
  "key_events": ["关键事件1", "关键事件2", "关键事件3"],
  "characters_involved": ["出场角色名(必须来自角色设定)"],
  "location": "主要场景地点",
  "mood": "氛围基调",
  "chapter_hook": "章末钩子(最后200字落点,未决冲突)",
  "foreshadowing_field": "本章伏笔设计,格式:[埋]伏笔描述(F001) 或 [收]F001 回收说明",
  "power_progression": "本章力量/能力体系推进",
  "story_beat": "结构节拍(catalyst/midpoint/all_is_lost/finale/dark_night/normal)",
  "emotional_arc": "情绪曲线",
  "tension_points": ["张力节点1", "张力节点2"],
  "chapter_goal": "本章目标与赌注",
  "payoff_design": "爽点链设计(期待→阻碍→反转→兑现)"
}}

硬性要求(违反视为不合格):
1. summary 必须具体,禁止"200字详细摘要""章节标题"等占位词
2. key_events 至少 3 条,每条不超过 90 字
3. foreshadowing_field 不得为空,必须埋设或回收伏笔
4. power_progression 不得为空
5. chapter_hook 必须是未决冲突,禁止模板化悬念句
6. story_beat 必须等于上面「最高优先级」指定的节拍,不得写成其他值
{feedback_section}
"""
