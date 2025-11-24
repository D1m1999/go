// Copyright 2009 The Go Authors. All rights reserved.
// Use of this source code is governed by a BSD-style
// license that can be found in the LICENSE file.

// Ported to Java from Go's text/tabwriter package

package com.tabwriter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

public class TabWriterTest {

    // Test data structure
    static class TestCase {
        String testname;
        int minwidth;
        int tabwidth;
        int padding;
        byte padchar;
        int flags;
        String src;
        String expected;

        TestCase(String testname, int minwidth, int tabwidth, int padding,
                 byte padchar, int flags, String src, String expected) {
            this.testname = testname;
            this.minwidth = minwidth;
            this.tabwidth = tabwidth;
            this.padding = padding;
            this.padchar = padchar;
            this.flags = flags;
            this.src = src;
            this.expected = expected;
        }
    }

    // Buffer implementation for testing
    static class Buffer extends OutputStream {
        private byte[] data;
        private int length;

        Buffer(int capacity) {
            data = new byte[capacity];
            length = 0;
        }

        @Override
        public void write(int b) {
            if (length >= data.length) {
                throw new RuntimeException("buffer.Write: buffer too small");
            }
            data[length++] = (byte) b;
        }

        @Override
        public void write(byte[] buf, int off, int len) {
            if (length + len > data.length) {
                throw new RuntimeException("buffer.Write: buffer too small");
            }
            System.arraycopy(buf, off, data, length, len);
            length += len;
        }

        void clear() {
            length = 0;
        }

        @Override
        public String toString() {
            return new String(data, 0, length, StandardCharsets.UTF_8);
        }
    }

    private void write(String testname, TabWriter w, String src) throws IOException {
        byte[] bytes = src.getBytes(StandardCharsets.UTF_8);
        int written = w.write(bytes);
        assertEquals(bytes.length, written,
            "test: " + testname + "\nsrc:\n" + src + "\nwritten mismatch");
    }

    private void verify(String testname, TabWriter w, Buffer b, String src, String expected) throws IOException {
        w.flush();
        String res = b.toString();
        assertEquals(expected, res,
            "test: " + testname + "\nsrc:\n" + src + "\nexpected:\n" + expected + "\nfound:\n" + res);
    }

    private void check(TestCase tc) throws IOException {
        Buffer b = new Buffer(1000);
        TabWriter w = new TabWriter();
        w.init(b, tc.minwidth, tc.tabwidth, tc.padding, tc.padchar, tc.flags);

        // write all at once
        String title = tc.testname + " (written all at once)";
        b.clear();
        write(title, w, tc.src);
        verify(title, w, b, tc.src, tc.expected);

        // write byte-by-byte
        title = tc.testname + " (written byte-by-byte)";
        b.clear();
        w.init(b, tc.minwidth, tc.tabwidth, tc.padding, tc.padchar, tc.flags);
        for (int i = 0; i < tc.src.length(); i++) {
            write(title, w, tc.src.substring(i, i + 1));
        }
        verify(title, w, b, tc.src, tc.expected);

        // write using Fibonacci slice sizes
        title = tc.testname + " (written in fibonacci slices)";
        b.clear();
        w.init(b, tc.minwidth, tc.tabwidth, tc.padding, tc.padchar, tc.flags);
        for (int i = 0, d = 0; i < tc.src.length(); ) {
            write(title, w, tc.src.substring(i, i + d));
            i += d;
            d++;
            if (i + d > tc.src.length()) {
                d = tc.src.length() - i;
            }
        }
        verify(title, w, b, tc.src, tc.expected);
    }

    static Stream<TestCase> testCases() {
        return Stream.of(
            new TestCase("1a", 8, 0, 1, (byte)'.', 0, "", ""),
            new TestCase("1a debug", 8, 0, 1, (byte)'.', TabWriter.DEBUG, "", ""),
            new TestCase("1b esc stripped", 8, 0, 1, (byte)'.', TabWriter.STRIP_ESCAPE,
                "\xff\xff", ""),
            new TestCase("1b esc", 8, 0, 1, (byte)'.', 0,
                "\xff\xff", "\xff\xff"),
            new TestCase("1c esc stripped", 8, 0, 1, (byte)'.', TabWriter.STRIP_ESCAPE,
                "\xff\t\xff", "\t"),
            new TestCase("1c esc", 8, 0, 1, (byte)'.', 0,
                "\xff\t\xff", "\xff\t\xff"),
            new TestCase("1d esc stripped", 8, 0, 1, (byte)'.', TabWriter.STRIP_ESCAPE,
                "\xff\"foo\t\n\tbar\"\xff", "\"foo\t\n\tbar\""),
            new TestCase("1d esc", 8, 0, 1, (byte)'.', 0,
                "\xff\"foo\t\n\tbar\"\xff", "\xff\"foo\t\n\tbar\"\xff"),
            new TestCase("1e esc stripped", 8, 0, 1, (byte)'.', TabWriter.STRIP_ESCAPE,
                "abc\xff\tdef", "abc\tdef"),
            new TestCase("1e esc", 8, 0, 1, (byte)'.', 0,
                "abc\xff\tdef", "abc\xff\tdef"),
            new TestCase("2", 8, 0, 1, (byte)'.', 0, "\n\n\n", "\n\n\n"),
            new TestCase("3", 8, 0, 1, (byte)'.', 0, "a\nb\nc", "a\nb\nc"),
            new TestCase("4a", 8, 0, 1, (byte)'.', 0, "\t", ""),
            new TestCase("4b", 8, 0, 1, (byte)'.', TabWriter.ALIGN_RIGHT, "\t", ""),
            new TestCase("5", 8, 0, 1, (byte)'.', 0, "*\t*", "*.......*"),
            new TestCase("5b", 8, 0, 1, (byte)'.', 0, "*\t*\n", "*.......*\n"),
            new TestCase("5c", 8, 0, 1, (byte)'.', 0, "*\t*\t", "*.......*"),
            new TestCase("5c debug", 8, 0, 1, (byte)'.', TabWriter.DEBUG,
                "*\t*\t", "*.......|*"),
            new TestCase("5d", 8, 0, 1, (byte)'.', TabWriter.ALIGN_RIGHT,
                "*\t*\t", ".......**"),
            new TestCase("6", 8, 0, 1, (byte)'.', 0, "\t\n", "........\n"),
            new TestCase("7a", 8, 0, 1, (byte)'.', 0, "a) foo", "a) foo"),
            new TestCase("7b", 8, 0, 1, (byte)' ', 0, "b) foo\tbar", "b) foo  bar"),
            new TestCase("7c", 8, 0, 1, (byte)'.', 0, "c) foo\tbar\t", "c) foo..bar"),
            new TestCase("7d", 8, 0, 1, (byte)'.', 0, "d) foo\tbar\n", "d) foo..bar\n"),
            new TestCase("7e", 8, 0, 1, (byte)'.', 0, "e) foo\tbar\t\n", "e) foo..bar.....\n"),
            new TestCase("7f", 8, 0, 1, (byte)'.', TabWriter.FILTER_HTML,
                "f) f&lt;o\t<b>bar</b>\t\n", "f) f&lt;o..<b>bar</b>.....\n"),
            new TestCase("7g", 8, 0, 1, (byte)'.', TabWriter.FILTER_HTML,
                "g) f&lt;o\t<b>bar</b>\t non-terminated entity &amp",
                "g) f&lt;o..<b>bar</b>..... non-terminated entity &amp"),
            new TestCase("7g debug", 8, 0, 1, (byte)'.', TabWriter.FILTER_HTML | TabWriter.DEBUG,
                "g) f&lt;o\t<b>bar</b>\t non-terminated entity &amp",
                "g) f&lt;o..|<b>bar</b>.....| non-terminated entity &amp"),
            new TestCase("8", 8, 0, 1, (byte)'*', 0, "Hello, world!\n", "Hello, world!\n"),
            new TestCase("9a", 1, 0, 0, (byte)'.', 0,
                "1\t2\t3\t4\n11\t222\t3333\t44444\n",
                "1.2..3...4\n11222333344444\n"),
            new TestCase("9b", 1, 0, 0, (byte)'.', TabWriter.FILTER_HTML,
                "1\t2<!---\f--->\t3\t4\n11\t222\t3333\t44444\n",
                "1.2<!---\f--->..3...4\n11222333344444\n"),
            new TestCase("9c", 1, 0, 0, (byte)'.', 0,
                "1\t2\t3\t4\f11\t222\t3333\t44444\n",
                "1234\n11222333344444\n"),
            new TestCase("9c debug", 1, 0, 0, (byte)'.', TabWriter.DEBUG,
                "1\t2\t3\t4\f11\t222\t3333\t44444\n",
                "1|2|3|4\n---\n11|222|3333|44444\n"),
            new TestCase("10a", 5, 0, 0, (byte)'.', 0,
                "1\t2\t3\t4\n", "1....2....3....4\n"),
            new TestCase("10b", 5, 0, 0, (byte)'.', 0,
                "1\t2\t3\t4\t\n", "1....2....3....4....\n"),
            new TestCase("11", 8, 0, 1, (byte)'.', 0,
                "本\tb\tc\naa\t本本本\tcccc\tddddd\naaa\tbbbb\n",
                "本.......b.......c\naa......本本本.....cccc....ddddd\naaa.....bbbb\n"),
            new TestCase("12a", 8, 0, 1, (byte)' ', TabWriter.ALIGN_RIGHT,
                "a\tè\tc\t\naa\tèèè\tcccc\tddddd\t\naaa\tèèèè\t\n",
                "       a       è       c\n      aa     èèè    cccc   ddddd\n     aaa    èèèè\n"),
            new TestCase("12b", 2, 0, 0, (byte)' ', 0,
                "a\tb\tc\naa\tbbb\tcccc\naaa\tbbbb\n",
                "a  b  c\naa bbbcccc\naaabbbb\n"),
            new TestCase("12c", 8, 0, 1, (byte)'_', 0,
                "a\tb\tc\naa\tbbb\tcccc\naaa\tbbbb\n",
                "a_______b_______c\naa______bbb_____cccc\naaa_____bbbb\n"),
            new TestCase("13a", 4, 0, 1, (byte)'-', 0,
                "4444\t日本語\t22\t1\t333\n999999999\t22\n7\t22\n\t\t\t88888888\n\n666666\t666666\t666666\t4444\n1\t1\t999999999\t0000000000\n",
                "4444------日本語-22--1---333\n999999999-22\n7---------22\n------------------88888888\n\n666666-666666-666666----4444\n1------1------999999999-0000000000\n"),
            new TestCase("13b", 4, 0, 3, (byte)'.', 0,
                "4444\t333\t22\t1\t333\n999999999\t22\n7\t22\n\t\t\t88888888\n\n666666\t666666\t666666\t4444\n1\t1\t999999999\t0000000000\n",
                "4444........333...22...1...333\n999999999...22\n7...........22\n....................88888888\n\n666666...666666...666666......4444\n1........1........999999999...0000000000\n"),
            new TestCase("13c", 8, 8, 1, (byte)'\t', TabWriter.FILTER_HTML,
                "4444\t333\t22\t1\t333\n999999999\t22\n7\t22\n\t\t\t88888888\n\n666666\t666666\t666666\t4444\n1\t1\t<font color=red attr=日本語>999999999</font>\t0000000000\n",
                "4444\t\t333\t22\t1\t333\n999999999\t22\n7\t\t22\n\t\t\t\t88888888\n\n666666\t666666\t666666\t\t4444\n1\t1\t<font color=red attr=日本語>999999999</font>\t0000000000\n"),
            new TestCase("14", 1, 0, 2, (byte)' ', TabWriter.ALIGN_RIGHT,
                ".0\t.3\t2.4\t-5.1\t\n23.0\t12345678.9\t2.4\t-989.4\t\n5.1\t12.0\t2.4\t-7.0\t\n.0\t0.0\t332.0\t8908.0\t\n.0\t-.3\t456.4\t22.1\t\n.0\t1.2\t44.4\t-13.3\t\t",
                "    .0          .3    2.4    -5.1\n  23.0  12345678.9    2.4  -989.4\n   5.1        12.0    2.4    -7.0\n    .0         0.0  332.0  8908.0\n    .0         -.3  456.4    22.1\n    .0         1.2   44.4   -13.3"),
            new TestCase("14 debug", 1, 0, 2, (byte)' ', TabWriter.ALIGN_RIGHT | TabWriter.DEBUG,
                ".0\t.3\t2.4\t-5.1\t\n23.0\t12345678.9\t2.4\t-989.4\t\n5.1\t12.0\t2.4\t-7.0\t\n.0\t0.0\t332.0\t8908.0\t\n.0\t-.3\t456.4\t22.1\t\n.0\t1.2\t44.4\t-13.3\t\t",
                "    .0|          .3|    2.4|    -5.1|\n  23.0|  12345678.9|    2.4|  -989.4|\n   5.1|        12.0|    2.4|    -7.0|\n    .0|         0.0|  332.0|  8908.0|\n    .0|         -.3|  456.4|    22.1|\n    .0|         1.2|   44.4|   -13.3|"),
            new TestCase("15a", 4, 0, 0, (byte)'.', 0, "a\t\tb", "a.......b"),
            new TestCase("15b", 4, 0, 0, (byte)'.', TabWriter.DISCARD_EMPTY_COLUMNS,
                "a\t\tb", "a.......b"),
            new TestCase("15c", 4, 0, 0, (byte)'.', TabWriter.DISCARD_EMPTY_COLUMNS,
                "a\013\013b", "a...b"),
            new TestCase("15d", 4, 0, 0, (byte)'.', TabWriter.ALIGN_RIGHT | TabWriter.DISCARD_EMPTY_COLUMNS,
                "a\013\013b", "...ab"),
            new TestCase("16a", 100, 100, 0, (byte)'\t', 0,
                "a\tb\t\td\na\tb\t\td\te\na\na\tb\tc\td\na\tb\tc\td\te\n",
                "a\tb\t\td\na\tb\t\td\te\na\na\tb\tc\td\na\tb\tc\td\te\n"),
            new TestCase("16b", 100, 100, 0, (byte)'\t', TabWriter.DISCARD_EMPTY_COLUMNS,
                "a\013b\013\013d\na\013b\013\013d\013e\na\na\013b\013c\013d\na\013b\013c\013d\013e\n",
                "a\tb\td\na\tb\td\te\na\na\tb\tc\td\na\tb\tc\td\te\n"),
            new TestCase("16b debug", 100, 100, 0, (byte)'\t', TabWriter.DISCARD_EMPTY_COLUMNS | TabWriter.DEBUG,
                "a\013b\013\013d\na\013b\013\013d\013e\na\na\013b\013c\013d\na\013b\013c\013d\013e\n",
                "a\t|b\t||d\na\t|b\t||d\t|e\na\na\t|b\t|c\t|d\na\t|b\t|c\t|d\t|e\n"),
            new TestCase("16c", 100, 100, 0, (byte)'\t', TabWriter.DISCARD_EMPTY_COLUMNS,
                "a\tb\t\td\na\tb\t\td\te\na\na\tb\tc\td\na\tb\tc\td\te\n",
                "a\tb\t\td\na\tb\t\td\te\na\na\tb\tc\td\na\tb\tc\td\te\n"),
            new TestCase("16c debug", 100, 100, 0, (byte)'\t', TabWriter.DISCARD_EMPTY_COLUMNS | TabWriter.DEBUG,
                "a\tb\t\td\na\tb\t\td\te\na\na\tb\tc\td\na\tb\tc\td\te\n",
                "a\t|b\t|\t|d\na\t|b\t|\t|d\t|e\na\na\t|b\t|c\t|d\na\t|b\t|c\t|d\t|e\n")
        );
    }

    @ParameterizedTest
    @MethodSource("testCases")
    void testTabWriter(TestCase tc) throws IOException {
        check(tc);
    }

    // Test panic during flush
    static class PanicWriter extends OutputStream {
        @Override
        public void write(int b) throws IOException {
            throw new IOException("cannot write");
        }

        @Override
        public void write(byte[] buf, int off, int len) throws IOException {
            throw new IOException("cannot write");
        }
    }

    @Test
    void testPanicDuringFlush() {
        PanicWriter p = new PanicWriter();
        TabWriter w = new TabWriter();
        w.init(p, 0, 0, 5, (byte)' ', 0);

        IOException ex = assertThrows(IOException.class, () -> {
            w.write("a".getBytes(StandardCharsets.UTF_8));
            w.flush();
        });

        assertEquals("cannot write", ex.getMessage());
    }

    @Test
    void testPanicDuringWrite() {
        PanicWriter p = new PanicWriter();
        TabWriter w = new TabWriter();
        w.init(p, 0, 0, 5, (byte)' ', 0);

        IOException ex = assertThrows(IOException.class, () -> {
            w.write("a\n\n".getBytes(StandardCharsets.UTF_8));
        });

        assertEquals("cannot write", ex.getMessage());
    }

    @Test
    void testNegativeParameters() {
        TabWriter w = new TabWriter();

        assertThrows(IllegalArgumentException.class, () -> {
            w.init(new ByteArrayOutputStream(), -1, 0, 0, (byte)' ', 0);
        });

        assertThrows(IllegalArgumentException.class, () -> {
            w.init(new ByteArrayOutputStream(), 0, -1, 0, (byte)' ', 0);
        });

        assertThrows(IllegalArgumentException.class, () -> {
            w.init(new ByteArrayOutputStream(), 0, 0, -1, (byte)' ', 0);
        });
    }
}
