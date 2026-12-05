package io.mikaple.crythst.creative.plot.flag;

/** Value type of a plot flag. */
public enum PlotFlagType {
    BOOLEAN,
    INTEGER,
    LONG,
    DOUBLE,
    STRING,
    ENUM,
    BLOCK_LIST,
    STRING_LIST,
    TIMED,
    MIXED,
    /** Internal flags are persisted but hidden from list/info and cannot be set by users. */
    INTERNAL
}
