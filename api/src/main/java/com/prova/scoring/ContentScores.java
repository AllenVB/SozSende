package com.prova.scoring;

/** AI content evaluation, five items of 0-20 each (SPEC 5). */
public record ContentScores(int relevance, int example, int structure, int roleFit, int concision) {

    public static final int MAX_ITEM = 20;

    public ContentScores {
        relevance = clamp(relevance);
        example = clamp(example);
        structure = clamp(structure);
        roleFit = clamp(roleFit);
        concision = clamp(concision);
    }

    public int total() {
        return relevance + example + structure + roleFit + concision;
    }

    /** Name of the weakest item (first one on ties, in schema order). */
    public String weakest() {
        String name = "relevance";
        int min = relevance;
        if (example < min) {
            min = example;
            name = "example";
        }
        if (structure < min) {
            min = structure;
            name = "structure";
        }
        if (roleFit < min) {
            min = roleFit;
            name = "role_fit";
        }
        if (concision < min) {
            name = "concision";
        }
        return name;
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(MAX_ITEM, v));
    }
}
