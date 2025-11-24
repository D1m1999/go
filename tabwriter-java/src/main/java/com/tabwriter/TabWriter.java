// Copyright 2009 The Go Authors. All rights reserved.
// Use of this source code is governed by a BSD-style
// license that can be found in the LICENSE file.

// Ported to Java from Go's text/tabwriter package

package com.tabwriter;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * TabWriter is a filter that inserts padding around tab-delimited
 * columns in its input to align them in the output.
 *
 * The TabWriter treats incoming bytes as UTF-8-encoded text consisting
 * of cells terminated by horizontal ('\t') or vertical ('\v') tabs,
 * and newline ('\n') or formfeed ('\f') characters; both newline and
 * formfeed act as line breaks.
 *
 * Tab-terminated cells in contiguous lines constitute a column. The
 * TabWriter inserts padding as needed to make all cells in a column have
 * the same width, effectively aligning the columns.
 */
public class TabWriter {

    // Formatting flags
    public static final int FILTER_HTML = 1 << 0;  // Ignore html tags and treat entities as single characters
    public static final int STRIP_ESCAPE = 1 << 1; // Strip Escape characters
    public static final int ALIGN_RIGHT = 1 << 2;  // Force right-alignment of cell content
    public static final int DISCARD_EMPTY_COLUMNS = 1 << 3; // Handle empty columns as if not present
    public static final int TAB_INDENT = 1 << 4;   // Always use tabs for indentation
    public static final int DEBUG = 1 << 5;        // Print a vertical bar between columns

    // Escape character
    public static final byte ESCAPE = (byte) 0xff;

    // A cell represents a segment of text terminated by tabs or line breaks
    private static class Cell {
        int size;   // cell size in bytes
        int width;  // cell width in runes
        boolean htab; // true if the cell is terminated by an htab ('\t')

        Cell() {
            this.size = 0;
            this.width = 0;
            this.htab = false;
        }

        Cell(int size, int width, boolean htab) {
            this.size = size;
            this.width = width;
            this.htab = htab;
        }

        Cell copy() {
            return new Cell(size, width, htab);
        }
    }

    // Configuration
    private OutputStream output;
    private int minwidth;
    private int tabwidth;
    private int padding;
    private byte[] padbytes;
    private int flags;

    // Current state
    private byte[] buf;      // collected text excluding tabs or line breaks
    private int bufLen;      // actual length of data in buf
    private int pos;         // buffer position up to which cell.width has been computed
    private Cell cell;       // current incomplete cell
    private byte endChar;    // terminating char of escaped sequence
    private List<List<Cell>> lines; // list of lines; each line is a list of cells
    private List<Integer> widths;   // list of column widths - re-used during formatting

    public TabWriter() {
        this.padbytes = new byte[8];
        this.buf = new byte[1024];
        this.bufLen = 0;
        this.cell = new Cell();
        this.lines = new ArrayList<>();
        this.widths = new ArrayList<>();
    }

    /**
     * Initialize the TabWriter with formatting parameters.
     *
     * @param output    the output stream
     * @param minwidth  minimal cell width including any padding
     * @param tabwidth  width of tab characters (equivalent number of spaces)
     * @param padding   padding added to a cell before computing its width
     * @param padchar   ASCII char used for padding
     * @param flags     formatting control flags
     * @return this TabWriter instance
     */
    public TabWriter init(OutputStream output, int minwidth, int tabwidth,
                         int padding, byte padchar, int flags) {
        if (minwidth < 0 || tabwidth < 0 || padding < 0) {
            throw new IllegalArgumentException("negative minwidth, tabwidth, or padding");
        }

        this.output = output;
        this.minwidth = minwidth;
        this.tabwidth = tabwidth;
        this.padding = padding;

        for (int i = 0; i < padbytes.length; i++) {
            padbytes[i] = padchar;
        }

        if (padchar == '\t') {
            // tab padding enforces left-alignment
            flags &= ~ALIGN_RIGHT;
        }
        this.flags = flags;

        reset();

        return this;
    }

    // Add a new line
    private void addLine(boolean flushed) {
        if (lines.size() > 0 && lines.size() < lines.size() + 1) {
            // Try to reuse existing capacity
        }

        List<Cell> newLine = new ArrayList<>();
        if (!flushed && lines.size() >= 1) {
            // The previous line is probably a good indicator
            int prevSize = lines.get(lines.size() - 1).size();
            newLine = new ArrayList<>(prevSize);
        }
        lines.add(newLine);
    }

    // Reset the current state
    private void reset() {
        bufLen = 0;
        pos = 0;
        cell = new Cell();
        endChar = 0;
        lines.clear();
        widths.clear();
        addLine(true);
    }

    // Internal error wrapper
    private static class OSError extends RuntimeException {
        OSError(IOException cause) {
            super(cause);
        }

        IOException getIOException() {
            return (IOException) getCause();
        }
    }

    private void write0(byte[] data) {
        write0(data, 0, data.length);
    }

    private void write0(byte[] data, int off, int len) {
        try {
            output.write(data, off, len);
        } catch (IOException e) {
            throw new OSError(e);
        }
    }

    private void writeN(byte[] src, int n) {
        while (n > src.length) {
            write0(src);
            n -= src.length;
        }
        write0(src, 0, n);
    }

    private static final byte[] NEWLINE = {'\n'};
    private static final byte[] TABS = "\t\t\t\t\t\t\t\t".getBytes(StandardCharsets.UTF_8);
    private static final byte[] VBAR = {'|'};
    private static final byte[] HBAR = "---\n".getBytes(StandardCharsets.UTF_8);

    private void writePadding(int textw, int cellw, boolean useTabs) {
        if (padbytes[0] == '\t' || useTabs) {
            // padding is done with tabs
            if (tabwidth == 0) {
                return; // tabs have no width - can't do any padding
            }
            // make cellw the smallest multiple of tabwidth
            cellw = (cellw + tabwidth - 1) / tabwidth * tabwidth;
            int n = cellw - textw; // amount of padding
            if (n < 0) {
                throw new RuntimeException("internal error");
            }
            writeN(TABS, (n + tabwidth - 1) / tabwidth);
            return;
        }

        // padding is done with non-tab characters
        writeN(padbytes, cellw - textw);
    }

    private int writeLines(int pos0, int line0, int line1) {
        int pos = pos0;
        for (int i = line0; i < line1; i++) {
            List<Cell> line = lines.get(i);

            // if TabIndent is set, use tabs to pad leading empty cells
            boolean useTabs = (flags & TAB_INDENT) != 0;

            for (int j = 0; j < line.size(); j++) {
                Cell c = line.get(j);

                if (j > 0 && (flags & DEBUG) != 0) {
                    // indicate column break
                    write0(VBAR);
                }

                if (c.size == 0) {
                    // empty cell
                    if (j < widths.size()) {
                        writePadding(c.width, widths.get(j), useTabs);
                    }
                } else {
                    // non-empty cell
                    useTabs = false;
                    if ((flags & ALIGN_RIGHT) == 0) { // align left
                        write0(buf, pos, c.size);
                        pos += c.size;
                        if (j < widths.size()) {
                            writePadding(c.width, widths.get(j), false);
                        }
                    } else { // align right
                        if (j < widths.size()) {
                            writePadding(c.width, widths.get(j), false);
                        }
                        write0(buf, pos, c.size);
                        pos += c.size;
                    }
                }
            }

            if (i + 1 == lines.size()) {
                // last buffered line - we don't have a newline, so just write
                // any outstanding buffered data
                write0(buf, pos, cell.size);
                pos += cell.size;
            } else {
                // not the last line - write newline
                write0(NEWLINE);
            }
        }
        return pos;
    }

    // Format the text between line0 and line1 (excluding line1)
    private int format(int pos0, int line0, int line1) {
        int pos = pos0;
        int column = widths.size();

        for (int thisLine = line0; thisLine < line1; thisLine++) {
            List<Cell> line = lines.get(thisLine);

            if (column >= line.size() - 1) {
                continue;
            }

            // column block begin
            int width = minwidth; // minimal column width
            boolean discardable = true; // true if all cells in this column are empty and "soft"

            int blockEnd = thisLine;
            for (; blockEnd < line1; blockEnd++) {
                line = lines.get(blockEnd);
                if (column >= line.size() - 1) {
                    break;
                }
                // cell exists in this column
                Cell c = line.get(column);
                // update width
                int w = c.width + padding;
                if (w > width) {
                    width = w;
                }
                // update discardable
                if (c.width > 0 || c.htab) {
                    discardable = false;
                }
            }
            // column block end

            // print unprinted lines until beginning of block
            pos = writeLines(pos, line0, thisLine);
            line0 = thisLine;

            // discard empty columns if necessary
            if (discardable && (flags & DISCARD_EMPTY_COLUMNS) != 0) {
                width = 0;
            }

            // format and print all columns to the right of this column
            widths.add(width);
            pos = format(pos, line0, blockEnd);
            widths.remove(widths.size() - 1);
            line0 = blockEnd;
            thisLine = blockEnd - 1; // will be incremented by loop
        }

        // print unprinted lines until end
        return writeLines(pos, line0, line1);
    }

    // Append text to current cell
    private void append(byte[] text, int off, int len) {
        if (bufLen + len > buf.length) {
            // grow buffer
            byte[] newBuf = new byte[Math.max(buf.length * 2, bufLen + len)];
            System.arraycopy(buf, 0, newBuf, 0, bufLen);
            buf = newBuf;
        }
        System.arraycopy(text, off, buf, bufLen, len);
        bufLen += len;
        cell.size += len;
    }

    // Update the cell width
    private void updateWidth() {
        cell.width += utf8RuneCount(buf, pos, bufLen - pos);
        pos = bufLen;
    }

    // Count UTF-8 runes in a byte array
    private static int utf8RuneCount(byte[] data, int off, int len) {
        int count = 0;
        int end = off + len;
        for (int i = off; i < end; ) {
            byte b = data[i];
            if ((b & 0x80) == 0) {
                // 1-byte character (ASCII)
                i++;
            } else if ((b & 0xe0) == 0xc0) {
                // 2-byte character
                i += 2;
            } else if ((b & 0xf0) == 0xe0) {
                // 3-byte character
                i += 3;
            } else if ((b & 0xf8) == 0xf0) {
                // 4-byte character
                i += 4;
            } else {
                // invalid UTF-8, count as 1
                i++;
            }
            count++;
        }
        return count;
    }

    // Start escaped mode
    private void startEscape(byte ch) {
        switch (ch) {
            case ESCAPE:
                endChar = ESCAPE;
                break;
            case '<':
                endChar = '>';
                break;
            case '&':
                endChar = ';';
                break;
        }
    }

    // Terminate escaped mode
    private void endEscape() {
        switch (endChar) {
            case ESCAPE:
                updateWidth();
                if ((flags & STRIP_ESCAPE) == 0) {
                    cell.width -= 2; // don't count the Escape chars
                }
                break;
            case '>': // tag of zero width
                break;
            case ';':
                cell.width++; // entity, count as one rune
                break;
        }
        pos = bufLen;
        endChar = 0;
    }

    // Terminate the current cell
    private int terminateCell(boolean htab) {
        cell.htab = htab;
        List<Cell> line = lines.get(lines.size() - 1);
        line.add(cell.copy());
        cell = new Cell();
        return line.size();
    }

    private void handlePanic(Exception err, String op) throws IOException {
        if (err instanceof OSError) {
            throw ((OSError) err).getIOException();
        }
        if (err instanceof RuntimeException) {
            throw (RuntimeException) err;
        }
        throw new RuntimeException("tabwriter: panic during " + op, err);
    }

    /**
     * Flush should be called after the last call to write() to ensure
     * that any data buffered in the TabWriter is written to output.
     */
    public void flush() throws IOException {
        try {
            flushNoDefers();
        } catch (Exception e) {
            handlePanic(e, "Flush");
        }
    }

    private void flushNoDefers() {
        // add current cell if not empty
        if (cell.size > 0) {
            if (endChar != 0) {
                // inside escape - terminate it even if incomplete
                endEscape();
            }
            terminateCell(false);
        }

        // format contents of buffer
        format(0, 0, lines.size());
        reset();
    }

    /**
     * Write data to the TabWriter.
     *
     * @param data the data to write
     * @return the number of bytes written
     * @throws IOException if an I/O error occurs
     */
    public int write(byte[] data) throws IOException {
        return write(data, 0, data.length);
    }

    /**
     * Write data to the TabWriter.
     *
     * @param data the data to write
     * @param off  the start offset in the data
     * @param len  the number of bytes to write
     * @return the number of bytes written
     * @throws IOException if an I/O error occurs
     */
    public int write(byte[] data, int off, int len) throws IOException {
        try {
            return writeInternal(data, off, len);
        } catch (Exception e) {
            handlePanic(e, "Write");
            return 0; // unreachable
        }
    }

    private int writeInternal(byte[] data, int off, int len) {
        int n = 0;
        int end = off + len;

        for (int i = off; i < end; i++) {
            byte ch = data[i];

            if (endChar == 0) {
                // outside escape
                switch (ch) {
                    case '\t':
                    case '\013': // \v (vertical tab)
                    case '\n':
                    case '\f':
                        // end of cell
                        append(data, off + n, i - (off + n));
                        updateWidth();
                        n = i + 1 - off; // ch consumed
                        int ncells = terminateCell(ch == '\t');

                        if (ch == '\n' || ch == '\f') {
                            // terminate line
                            addLine(ch == '\f');
                            if (ch == '\f' || ncells == 1) {
                                flushNoDefers();
                                if (ch == '\f' && (flags & DEBUG) != 0) {
                                    // indicate section break
                                    write0(HBAR);
                                }
                            }
                        }
                        break;

                    case ESCAPE:
                        // start of escaped sequence
                        append(data, off + n, i - (off + n));
                        updateWidth();
                        n = i - off;
                        if ((flags & STRIP_ESCAPE) != 0) {
                            n++; // strip Escape
                        }
                        startEscape(ESCAPE);
                        break;

                    case '<':
                    case '&':
                        // possibly an html tag/entity
                        if ((flags & FILTER_HTML) != 0) {
                            // begin of tag/entity
                            append(data, off + n, i - (off + n));
                            updateWidth();
                            n = i - off;
                            startEscape(ch);
                        }
                        break;
                }
            } else {
                // inside escape
                if (ch == endChar) {
                    // end of tag/entity
                    int j = i + 1;
                    if (ch == ESCAPE && (flags & STRIP_ESCAPE) != 0) {
                        j = i; // strip Escape
                    }
                    append(data, off + n, j - (off + n));
                    n = i + 1 - off; // ch consumed
                    endEscape();
                }
            }
        }

        // append leftover text
        append(data, off + n, end - (off + n));
        return len;
    }

    /**
     * Create a new TabWriter with the specified formatting parameters.
     *
     * @param output    the output stream
     * @param minwidth  minimal cell width including any padding
     * @param tabwidth  width of tab characters (equivalent number of spaces)
     * @param padding   padding added to a cell before computing its width
     * @param padchar   ASCII char used for padding
     * @param flags     formatting control flags
     * @return a new TabWriter instance
     */
    public static TabWriter newWriter(OutputStream output, int minwidth, int tabwidth,
                                      int padding, byte padchar, int flags) {
        return new TabWriter().init(output, minwidth, tabwidth, padding, padchar, flags);
    }
}
