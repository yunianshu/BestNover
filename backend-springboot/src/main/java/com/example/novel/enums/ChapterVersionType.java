package com.example.novel.enums;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum ChapterVersionType {
    outline,
    draft,
    reviewed,
    revised,
    deai,
    polished,
    @JsonProperty("final") final_version
}
