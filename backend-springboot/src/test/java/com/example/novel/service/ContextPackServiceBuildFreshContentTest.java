package com.example.novel.service;

import com.example.novel.domain.Bible;
import com.example.novel.domain.Character;
import com.example.novel.domain.Chapter;
import com.example.novel.domain.NovelOutline;
import com.example.novel.domain.Project;
import com.example.novel.enums.OutlineStatus;
import com.example.novel.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * #正文循环修复回归:验证 buildFreshContent 把本章 FINAL 大纲注入正文上下文。
 * 根因:此前 buildFreshContent 只注入前章大纲做去重,从未注入本章大纲,
 * writer 拿不到"本章该写什么",退回保守续写导致结构循环。
 */
class ContextPackServiceBuildFreshContentTest {

    private ProjectRepository projectRepository;
    private BibleRepository bibleRepository;
    private CharacterRepository characterRepository;
    private CharacterStateRepository characterStateRepository;
    private ChapterRepository chapterRepository;
    private ForeshadowingRepository foreshadowingRepository;
    private OutlineRepository outlineRepository;
    private ContextPackService service;

    @BeforeEach
    void setUp() {
        // mock 全部 14 个依赖;buildFreshContent 只用到 7 个,其余返回空集合即可
        projectRepository = mock(ProjectRepository.class);
        bibleRepository = mock(BibleRepository.class);
        characterRepository = mock(CharacterRepository.class);
        characterStateRepository = mock(CharacterStateRepository.class);
        chapterRepository = mock(ChapterRepository.class);
        foreshadowingRepository = mock(ForeshadowingRepository.class);
        outlineRepository = mock(OutlineRepository.class);

        Project project = new Project();
        project.setId(1L);
        project.setName("测试项目");
        project.setStyle("悬疑");
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));

        when(bibleRepository.findByProjectIdOrderByPriorityDesc(anyLong())).thenReturn(List.of());
        when(characterRepository.findByProjectId(anyLong())).thenReturn(List.of());
        when(foreshadowingRepository.findByProjectIdAndCurrentStatusNot(anyLong(), any())).thenReturn(List.of());

        service = new ContextPackService(
                mock(ContextPackRepository.class),
                mock(ContextPackItemRepository.class),
                bibleRepository,
                mock(TaskRepository.class),
                chapterRepository,
                characterRepository,
                characterStateRepository,
                foreshadowingRepository,
                mock(PlotThreadRepository.class),
                mock(AuthorStyleProfileRepository.class),
                mock(ForbiddenPhraseRepository.class),
                projectRepository,
                outlineRepository,
                mock(JobService.class));
    }

    private NovelOutline outline(int chapterNo, String goal, String keyEvents, String beat) {
        NovelOutline o = new NovelOutline();
        o.setId((long) chapterNo);
        o.setProjectId(1L);
        o.setChapterNo(chapterNo);
        o.setChapterGoal(goal);
        o.setKeyEvents(keyEvents);
        o.setStoryBeat(beat);
        o.setPayoffDesign("回收设计" + chapterNo);
        o.setLocation("场景" + chapterNo);
        o.setChapterHook("钩子" + chapterNo);
        o.setStatus(OutlineStatus.FINAL);
        return o;
    }

    @Test
    void buildFreshContent_injectsCurrentChapterOutline() {
        // 本章(第3章)有 FINAL 大纲 → 必须注入"四甲、本章大纲"
        NovelOutline current = outline(3, "揭示胸针真相",
                "[\"主角识破胸针伪装\",\"遭遇伏击\",\"脱身后获得线索\"]", "rising_action");
        NovelOutline prev = outline(2, "前章目标", "[\"前章事件A\",\"前章事件B\"]", "catalyst");
        when(outlineRepository.findByProjectIdAndStatusOrderByIdAsc(1L, OutlineStatus.FINAL))
                .thenReturn(List.of(prev, current));
        when(chapterRepository.findByProjectIdAndChapterNoLessThanOrderByChapterNoDesc(anyLong(), any()))
                .thenReturn(List.of());

        String content = service.buildFreshContent(1L, 3);

        assertThat(content).contains("## 四甲、本章大纲");
        assertThat(content).contains("揭示胸针真相");
        assertThat(content).contains("主角识破胸针伪装");
        assertThat(content).contains("遭遇伏击");
        assertThat(content).contains("rising_action");
        assertThat(content).contains("回收设计3");
        assertThat(content).contains("钩子3");
    }

    @Test
    void buildFreshContent_stillInjectsPrevChapterDedup() {
        // 本章大纲注入不应破坏原有的前章去重段
        NovelOutline current = outline(3, "本章目标", "[\"本章事件\"]", "rising_action");
        NovelOutline prev = outline(2, "前章目标", "[\"前章事件A\",\"前章事件B\"]", "catalyst");
        when(outlineRepository.findByProjectIdAndStatusOrderByIdAsc(1L, OutlineStatus.FINAL))
                .thenReturn(List.of(prev, current));
        when(chapterRepository.findByProjectIdAndChapterNoLessThanOrderByChapterNoDesc(anyLong(), any()))
                .thenReturn(List.of());

        String content = service.buildFreshContent(1L, 3);

        assertThat(content).contains("## 四甲、本章大纲");
        assertThat(content).contains("## 四补、前章已用事件");
        assertThat(content).contains("前章事件A");
    }

    @Test
    void buildFreshContent_noCurrentOutline_doesNotCrash() {
        // 本章尚无 FINAL 大纲(如大纲还没生成)→ 不注入"四甲"段,不报错
        NovelOutline prev = outline(2, "前章目标", "[\"前章事件A\"]", "catalyst");
        when(outlineRepository.findByProjectIdAndStatusOrderByIdAsc(1L, OutlineStatus.FINAL))
                .thenReturn(List.of(prev)); // 没有第3章
        when(chapterRepository.findByProjectIdAndChapterNoLessThanOrderByChapterNoDesc(anyLong(), any()))
                .thenReturn(List.of());

        String content = service.buildFreshContent(1L, 3);

        assertThat(content).doesNotContain("## 四甲、本章大纲");
        assertThat(content).doesNotContain("本章目标");
        // 前章去重仍正常
        assertThat(content).contains("## 四补、前章已用事件");
    }

    @Test
    void buildFreshContent_noOutlinesAtAll_minimalContext() {
        // 完全没有大纲 → 两个段都不注入,但仍返回有效上下文(章号锁定等)
        when(outlineRepository.findByProjectIdAndStatusOrderByIdAsc(1L, OutlineStatus.FINAL))
                .thenReturn(List.of());
        when(chapterRepository.findByProjectIdAndChapterNoLessThanOrderByChapterNoDesc(anyLong(), any()))
                .thenReturn(List.of());

        String content = service.buildFreshContent(1L, 1);

        assertThat(content).contains("## 〇、章节锁定");
        assertThat(content).contains("第 1 章");
        assertThat(content).doesNotContain("## 四甲、本章大纲");
        assertThat(content).doesNotContain("## 四补、前章已用事件");
    }

    @Test
    void buildFreshContent_currentOutlineWithPrevChapters_fullChain() {
        // 完整链路:有前章正文 + 本章大纲 + 前章大纲 → 三者都注入
        NovelOutline current = outline(4, "本章目标", "[\"本章关键事件\"]", "midpoint");
        NovelOutline p3 = outline(3, "p3目标", "[\"p3事件\"]", "rising_action");
        NovelOutline p2 = outline(2, "p2目标", "[\"p2事件\"]", "catalyst");
        when(outlineRepository.findByProjectIdAndStatusOrderByIdAsc(1L, OutlineStatus.FINAL))
                .thenReturn(List.of(p2, p3, current));

        Chapter prevCh = new Chapter();
        prevCh.setChapterNo(3);
        prevCh.setSummary("前章摘要内容");
        when(chapterRepository.findByProjectIdAndChapterNoLessThanOrderByChapterNoDesc(anyLong(), any()))
                .thenReturn(List.of(prevCh));

        String content = service.buildFreshContent(1L, 4);

        // 前章正文段
        assertThat(content).contains("## 四、前章正文");
        assertThat(content).contains("前章摘要内容");
        // 本章大纲段
        assertThat(content).contains("## 四甲、本章大纲");
        assertThat(content).contains("midpoint");
        // 前章去重段(含 p3、p2)
        assertThat(content).contains("## 四补、前章已用事件");
        assertThat(content).contains("p3事件");
        assertThat(content).contains("p2事件");
    }
}
