package com.solvitaire.rewrite;

enum RewriteVariant {
    KLONDIKE("klondike"),
    SPIDER("spider"),
    FREECELL("freecell"),
    PYRAMID("pyramid"),
    TRIPEAKS("tripeaks");

    private final String slug;

    RewriteVariant(String slug) {
        this.slug = slug;
    }

    String slug() {
        return this.slug;
    }

    static RewriteVariant detect(String headerLine) {
        String normalized = headerLine == null ? "" : headerLine.trim().toLowerCase();
        if (!normalized.isEmpty() && normalized.charAt(0) == '\ufeff') {
            normalized = normalized.substring(1);
        }
        int commaIndex = normalized.indexOf(',');
        String slug = commaIndex >= 0 ? normalized.substring(0, commaIndex) : normalized;
        for (RewriteVariant variant : values()) {
            if (variant.slug.equals(slug)) {
                return variant;
            }
        }
        throw new IllegalArgumentException("Unsupported variant: " + headerLine);
    }
}