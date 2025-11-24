// Simple test runner without JUnit dependencies

package com.tabwriter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class SimpleTest {

    private static int testsPassed = 0;
    private static int testsFailed = 0;

    private static void assertEquals(String expected, String actual, String message) {
        if (expected.equals(actual)) {
            testsPassed++;
            System.out.println("✓ " + message);
        } else {
            testsFailed++;
            System.out.println("✗ " + message);
            System.out.println("  Expected: " + escape(expected));
            System.out.println("  Actual:   " + escape(actual));
        }
    }

    private static String escape(String s) {
        return s.replace("\n", "\\n")
                .replace("\t", "\\t")
                .replace("\r", "\\r")
                .replace("\f", "\\f");
    }

    private static void testBasic() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TabWriter w = new TabWriter();
        w.init(out, 8, 0, 1, (byte)'.', 0);
        w.write("*\t*".getBytes(StandardCharsets.UTF_8));
        w.flush();

        String result = out.toString(StandardCharsets.UTF_8);
        String expected = "*.......*";
        assertEquals(expected, result, "Basic tab test");
    }

    private static void testMultiLine() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TabWriter w = new TabWriter();
        w.init(out, 8, 0, 1, (byte)'.', 0);
        w.write("a\tb\tc\n".getBytes(StandardCharsets.UTF_8));
        w.write("aa\tbbb\tcccc\n".getBytes(StandardCharsets.UTF_8));
        w.write("aaa\tbbbb\n".getBytes(StandardCharsets.UTF_8));
        w.flush();

        String result = out.toString(StandardCharsets.UTF_8);
        String expected = "a.......b.......c\naa......bbb.....cccc\naaa.....bbbb\n";
        assertEquals(expected, result, "Multi-line test");
    }

    private static void testRightAlign() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TabWriter w = new TabWriter();
        w.init(out, 8, 0, 1, (byte)'.', TabWriter.ALIGN_RIGHT);
        w.write("*\t*\t".getBytes(StandardCharsets.UTF_8));
        w.flush();

        String result = out.toString(StandardCharsets.UTF_8);
        String expected = ".......**";
        assertEquals(expected, result, "Right-align test");
    }

    private static void testDebugMode() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TabWriter w = new TabWriter();
        w.init(out, 8, 0, 1, (byte)'.', TabWriter.DEBUG);
        w.write("*\t*\t".getBytes(StandardCharsets.UTF_8));
        w.flush();

        String result = out.toString(StandardCharsets.UTF_8);
        String expected = "*.......|*";
        assertEquals(expected, result, "Debug mode test");
    }

    private static void testEscapeStripped() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TabWriter w = new TabWriter();
        w.init(out, 8, 0, 1, (byte)'.', TabWriter.STRIP_ESCAPE);
        byte[] data = new byte[] {(byte)0xff, '\t', (byte)0xff};
        w.write(data);
        w.flush();

        String result = out.toString(StandardCharsets.UTF_8);
        String expected = "\t";
        assertEquals(expected, result, "Escape stripped test");
    }

    private static void testHTMLFilter() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TabWriter w = new TabWriter();
        w.init(out, 8, 0, 1, (byte)'.', TabWriter.FILTER_HTML);
        w.write("f) f&lt;o\t<b>bar</b>\t\n".getBytes(StandardCharsets.UTF_8));
        w.flush();

        String result = out.toString(StandardCharsets.UTF_8);
        String expected = "f) f&lt;o..<b>bar</b>.....\n";
        assertEquals(expected, result, "HTML filter test");
    }

    private static void testUTF8() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TabWriter w = new TabWriter();
        w.init(out, 8, 0, 1, (byte)'.', 0);
        w.write("本\tb\tc\n".getBytes(StandardCharsets.UTF_8));
        w.flush();

        String result = out.toString(StandardCharsets.UTF_8);
        String expected = "本.......b.......c\n";
        assertEquals(expected, result, "UTF-8 test");
    }

    private static void testDiscardEmptyColumns() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TabWriter w = new TabWriter();
        w.init(out, 4, 0, 0, (byte)'.', TabWriter.DISCARD_EMPTY_COLUMNS);
        w.write("a\013\013b".getBytes(StandardCharsets.UTF_8));
        w.flush();

        String result = out.toString(StandardCharsets.UTF_8);
        String expected = "a...b";
        assertEquals(expected, result, "Discard empty columns test");
    }

    private static void testFormfeed() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TabWriter w = new TabWriter();
        w.init(out, 1, 0, 0, (byte)'.', 0);
        w.write("1\t2\t3\t4\f11\t222\t3333\t44444\n".getBytes(StandardCharsets.UTF_8));
        w.flush();

        String result = out.toString(StandardCharsets.UTF_8);
        String expected = "1234\n11222333344444\n";
        assertEquals(expected, result, "Formfeed test");
    }

    private static void testElastic() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TabWriter w = TabWriter.newWriter(out, 0, 0, 1, (byte)'.',
            TabWriter.ALIGN_RIGHT | TabWriter.DEBUG);

        w.write("a\tb\tc\n".getBytes(StandardCharsets.UTF_8));
        w.write("aa\tbb\tcc\n".getBytes(StandardCharsets.UTF_8));
        w.write("aaa\t\n".getBytes(StandardCharsets.UTF_8));
        w.write("aaaa\tdddd\teeee\n".getBytes(StandardCharsets.UTF_8));
        w.flush();

        String result = out.toString(StandardCharsets.UTF_8);
        String expected = "....a|..b|c\n...aa|.bb|cc\n..aaa|\n.aaaa|.dddd|eeee\n";
        assertEquals(expected, result, "Elastic tabstops test");
    }

    public static void main(String[] args) {
        System.out.println("Running TabWriter Tests...\n");

        try {
            testBasic();
            testMultiLine();
            testRightAlign();
            testDebugMode();
            testEscapeStripped();
            testHTMLFilter();
            testUTF8();
            testDiscardEmptyColumns();
            testFormfeed();
            testElastic();
        } catch (Exception e) {
            testsFailed++;
            System.out.println("✗ Exception: " + e.getMessage());
            e.printStackTrace();
        }

        System.out.println("\n====================================");
        System.out.println("Tests passed: " + testsPassed);
        System.out.println("Tests failed: " + testsFailed);
        System.out.println("====================================");

        if (testsFailed > 0) {
            System.exit(1);
        }
    }
}
