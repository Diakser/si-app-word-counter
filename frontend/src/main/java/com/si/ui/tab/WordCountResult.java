package com.si.ui.tab;

public class WordCountResult {
    private final String word;
    private final int count;

    public WordCountResult(String word, int count) {
        this.word = word;
        this.count = count;
    }

    public String getWord() {
        return word;
    }

    public int getCount() {
        return count;
    }
}