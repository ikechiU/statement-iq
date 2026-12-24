package dev.ikechi.statementiq;

/** A word and where it is on the page, in points from the top left. */
record Word(int page, double left, double right, double baseline, String text) {
}
