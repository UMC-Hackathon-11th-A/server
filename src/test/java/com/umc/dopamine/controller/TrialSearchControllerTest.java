package com.umc.dopamine.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.dopamine.entity.Category;
import com.umc.dopamine.entity.Trial;
import com.umc.dopamine.entity.Vote;
import com.umc.dopamine.repository.CategoryRepository;
import com.umc.dopamine.repository.TrialRepository;
import com.umc.dopamine.repository.VoteRepository;
import com.umc.dopamine.support.TestLogin;
import com.umc.dopamine.support.TestLogin.TestMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TrialSearchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private TrialRepository trialRepository;

    @Autowired
    private VoteRepository voteRepository;

    private TestMember me;
    private Category love;
    private Category free;

    @BeforeEach
    void setUp() throws Exception {
        me = TestLogin.signUpAndLogin(mockMvc, "find01", "검색러");
        love = findCategory("연애");
        free = findCategory("자유");
        saveTrial(love, "카톡 읽씹 3시간, 이별 사유 된다?");
        saveTrial(free, "짜장 vs 짬뽕 영원한 논쟁");
        saveTrial(free, "단톡방 카톡 답장 강요 문화");
        saveTrial(free, "할인율 100% 쿠폰은 사기인가");
        saveTrial(free, "snake_case 변수명 선호 논쟁");
    }

    @Test
    void 제목에_검색어가_포함된_재판을_최신순으로_찾는다() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("keyword", "카톡").param("sort", "latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].title").value("단톡방 카톡 답장 강요 문화"))
                .andExpect(jsonPath("$.data.content[1].title").value("카톡 읽씹 3시간, 이별 사유 된다?"));
    }

    @Test
    void sort가_없으면_인기순으로_투표가_많은_재판이_먼저_나온다() throws Exception {
        Trial older = findTrial("카톡 읽씹 3시간, 이별 사유 된다?");
        voteRepository.save(new Vote(older.getId(), 10L, 101L));
        voteRepository.save(new Vote(older.getId(), 11L, 101L));

        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("keyword", "카톡"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].title").value("카톡 읽씹 3시간, 이별 사유 된다?"))
                .andExpect(jsonPath("$.data.content[1].title").value("단톡방 카톡 답장 강요 문화"));

        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("keyword", "카톡").param("sort", "popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].title").value("카톡 읽씹 3시간, 이별 사유 된다?"));
    }

    @Test
    void 검색_정렬_기준이_잘못되면_INVALID_SORT() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("keyword", "카톡").param("sort", "random"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SORT"));
    }

    @Test
    void categoryId를_함께_보내면_그_카테고리_안에서만_찾는다() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("keyword", "카톡").param("categoryId", love.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].categoryName").value("연애"));
    }

    @Test
    void 검색어_앞뒤_공백은_무시한다() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("keyword", "  짬뽕  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void 결과가_없으면_오류가_아니라_빈_배열() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("keyword", "없는검색어"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content.length()").value(0))
                .andExpect(jsonPath("$.data.totalElements").value(0))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    void 퍼센트와_밑줄은_와일드카드가_아니라_글자로_검색한다() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("keyword", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].title").value("할인율 100% 쿠폰은 사기인가"));

        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("keyword", "_"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].title").value("snake_case 변수명 선호 논쟁"));
    }

    @Test
    void 영문은_대소문자를_구분하지_않는다() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("keyword", "SNAKE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void 검색어가_공백뿐이면_INVALID_INPUT() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("keyword", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void 검색어가_40자를_넘으면_INVALID_INPUT() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("keyword", "가".repeat(41)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void 없는_카테고리를_지정하면_404_CATEGORY_NOT_FOUND() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("keyword", "카톡").param("categoryId", "9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATEGORY_NOT_FOUND"));
    }

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mockMvc.perform(get("/api/trials").param("keyword", "카톡"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    private Trial findTrial(String title) {
        return trialRepository.findAll().stream()
                .filter(t -> t.getTitle().equals(title)).findFirst().orElseThrow();
    }

    private Category findCategory(String name) {
        return categoryRepository.findAll().stream()
                .filter(c -> c.getName().equals(name)).findFirst().orElseThrow();
    }

    private void saveTrial(Category category, String title) {
        trialRepository.save(new Trial(me.memberId(), category, title, "본문은 열 글자 이상입니다."));
    }
}
