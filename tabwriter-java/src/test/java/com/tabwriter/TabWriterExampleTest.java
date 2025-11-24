// Copyright 2012 The Go Authors. All rights reserved.
// Use of this source code is governed by a BSD-style
// license that can be found in the LICENSE file.

// Ported to Java from Go's text/tabwriter package

package com.tabwriter;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class TabWriterExampleTest {

    @Test
    void exampleWriterInit() throws IOException {
        ByteArrayOutputStream out1 = new ByteArrayOutputStream();
        TabWriter w = new TabWriter();

        // Format in tab-separated columns with a tab stop of 8.
        w.init(out1, 0, 8, 0, (byte)'\t', 0);
        w.write("a\tb\tc\td\t.\n".getBytes(StandardCharsets.UTF_8));
        w.write("123\t12345\t1234567\t123456789\t.\n".getBytes(StandardCharsets.UTF_8));
        w.write("\n".getBytes(StandardCharsets.UTF_8));
        w.flush();

        String expected1 = "a\tb\tc\td\t\t.\n" +
                          "123\t12345\t1234567\t123456789\t.\n" +
                          "\n";
        assertEquals(expected1, out1.toString(StandardCharsets.UTF_8));

        // Format right-aligned in space-separated columns of minimal width 5
        // and at least one blank of padding (so wider column entries do not
        // touch each other).
        ByteArrayOutputStream out2 = new ByteArrayOutputStream();
        w.init(out2, 5, 0, 1, (byte)' ', TabWriter.ALIGN_RIGHT);
        w.write("a\tb\tc\td\t.\n".getBytes(StandardCharsets.UTF_8));
        w.write("123\t12345\t1234567\t123456789\t.\n".getBytes(StandardCharsets.UTF_8));
        w.write("\n".getBytes(StandardCharsets.UTF_8));
        w.flush();

        String expected2 = "    a     b       c         d.\n" +
                          "  123 12345 1234567 123456789.\n" +
                          "\n";
        assertEquals(expected2, out2.toString(StandardCharsets.UTF_8));
    }

    @Test
    void exampleElastic() throws IOException {
        // Observe how the b's and the d's, despite appearing in the
        // second cell of each line, belong to different columns.
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TabWriter w = TabWriter.newWriter(out, 0, 0, 1, (byte)'.',
            TabWriter.ALIGN_RIGHT | TabWriter.DEBUG);

        w.write("a\tb\tc\n".getBytes(StandardCharsets.UTF_8));
        w.write("aa\tbb\tcc\n".getBytes(StandardCharsets.UTF_8));
        w.write("aaa\t\n".getBytes(StandardCharsets.UTF_8)); // trailing tab
        w.write("aaaa\tdddd\teeee\n".getBytes(StandardCharsets.UTF_8));
        w.flush();

        String expected = "....a|..b|c\n" +
                         "...aa|.bb|cc\n" +
                         "..aaa|\n" +
                         ".aaaa|.dddd|eeee\n";
        assertEquals(expected, out.toString(StandardCharsets.UTF_8));
    }

    @Test
    void exampleTrailingTab() throws IOException {
        // Observe that the third line has no trailing tab,
        // so its final cell is not part of an aligned column.
        final int padding = 3;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TabWriter w = TabWriter.newWriter(out, 0, 0, padding, (byte)'-',
            TabWriter.ALIGN_RIGHT | TabWriter.DEBUG);

        w.write("a\tb\taligned\t\n".getBytes(StandardCharsets.UTF_8));
        w.write("aa\tbb\taligned\t\n".getBytes(StandardCharsets.UTF_8));
        w.write("aaa\tbbb\tunaligned\n".getBytes(StandardCharsets.UTF_8)); // no trailing tab
        w.write("aaaa\tbbbb\taligned\t\n".getBytes(StandardCharsets.UTF_8));
        w.flush();

        String expected = "------a|------b|---aligned|\n" +
                         "-----aa|-----bb|---aligned|\n" +
                         "----aaa|----bbb|unaligned\n" +
                         "---aaaa|---bbbb|---aligned|\n";
        assertEquals(expected, out.toString(StandardCharsets.UTF_8));
    }
}
