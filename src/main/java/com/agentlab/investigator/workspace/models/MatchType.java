package com.agentlab.investigator.workspace.models;

public enum MatchType {

    // 权重越小越靠前
    DECLARATION(0, "class / method / field / annotation / xml tag / sql ddl"),
    USAGE(1, "reference, call or plain code line"),
    IMPORT(2, "import / package / using / #include"),
    COMMENT(3, "comment line");

    private final int order;
    private final String description;

    MatchType(int order, String description) {
        this.order = order;
        this.description = description;
    }

    public int getOrder() {
        return order;
    }

    public String getDescription() {
        return description;
    }
}
