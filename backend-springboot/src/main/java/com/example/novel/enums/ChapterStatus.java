package com.example.novel.enums;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum ChapterStatus {
    draft,
    reviewed,
    revised,
    polished,
    @JsonProperty("final") final_chapter
}
