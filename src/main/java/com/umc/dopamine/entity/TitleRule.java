package com.umc.dopamine.entity;

/**
 * 칭호 이름과 화면·문서에 표시하는 획득 조건이다.
 *
 * @author 최준혁
 */
public enum TitleRule {

    NO_ARGUMENT("아묻따!", "작성한 활성 의견 없이 앞서는 선택지에 투표"),
    MINORITY("독고다이", "3표 이상인 재판에서 득표율이 3분의 1 이하인 선택지에 투표"),
    COMMENTER("프로 참견러", "의견 1개 작성"),
    CHAOS("혼돈의 제보자", "같은 재판에 답글 2개 작성"),
    FACTORY("안건 공장", "내가 작성한 재판 2개에 각각 3표 이상 받기"),
    COMEBACK_VOTER("계란으로 바위를…", "4표 이상인 재판에서 한 표 차로 뒤진 선택지에 투표해 동률 만들기"),
    PERSUADER("도를 아십니까?", "내 의견에 반대 선택지 투표자의 공감 2개 받기"),
    BALANCE("황밸", "내가 작성한 재판에서 2표 이상으로 동률 달성"),
    TOURIST("제가 LA에 있을때…", "서로 다른 카테고리 2곳의 재판에 원댓글 작성"),
    UNNOTICED("배설가", "아직 공감이 없는 원댓글 3개 작성"),
    OBJECTION("이의 있음!", "공감 2개 이상·추천 상위 3개인 내 의견의 선택지가 4표 이상 재판에서 한 표 차 열세를 따라잡기");

    private final String titleName;
    private final String conditionText;

    TitleRule(String titleName, String conditionText) {
        this.titleName = titleName;
        this.conditionText = conditionText;
    }

    public String getTitleName() {
        return titleName;
    }

    public String getConditionText() {
        return conditionText;
    }
}
