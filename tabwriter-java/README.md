# TabWriter - Java Port

This is a Java port of Go's `text/tabwriter` package. It implements a write filter that translates tabbed columns in input into properly aligned text using the Elastic Tabstops algorithm.

## Overview

The TabWriter class is a filter that inserts padding around tab-delimited columns in its input to align them in the output. It treats incoming bytes as UTF-8-encoded text consisting of cells terminated by horizontal (`\t`) or vertical (`\v`) tabs, and newline (`\n`) or formfeed (`\f`) characters.

## Features

- **Elastic Tabstops**: Automatically aligns columns based on content width
- **UTF-8 Support**: Properly handles multi-byte Unicode characters
- **HTML Filtering**: Can filter HTML tags and entities (optional)
- **Escape Sequences**: Support for escaped text that should not be formatted
- **Alignment Options**: Left-align (default) or right-align columns
- **Debug Mode**: Visual column separators for debugging
- **Configurable Padding**: Control minimum width, tab width, and padding characters

## Usage

### Basic Example

```java
import com.tabwriter.TabWriter;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

ByteArrayOutputStream out = new ByteArrayOutputStream();
TabWriter w = new TabWriter();

// Initialize with: minwidth=8, tabwidth=0, padding=1, padchar='.', flags=0
w.init(out, 8, 0, 1, (byte)'.', 0);

// Write tab-delimited data
w.write("Name\tAge\tCity\n".getBytes(StandardCharsets.UTF_8));
w.write("Alice\t30\tNew York\n".getBytes(StandardCharsets.UTF_8));
w.write("Bob\t25\tLos Angeles\n".getBytes(StandardCharsets.UTF_8));

// Flush to output
w.flush();

System.out.println(out.toString(StandardCharsets.UTF_8));
// Output:
// Name....Age.....City
// Alice...30......New York
// Bob.....25......Los Angeles
```

### Right-Aligned Columns

```java
TabWriter w = TabWriter.newWriter(out, 5, 0, 1, (byte)' ',
    TabWriter.ALIGN_RIGHT);

w.write("a\tb\tc\n".getBytes(StandardCharsets.UTF_8));
w.write("123\t12345\t1234567\n".getBytes(StandardCharsets.UTF_8));
w.flush();

// Output:
//     a     b       c
//   123 12345 1234567
```

### Debug Mode

```java
TabWriter w = TabWriter.newWriter(out, 0, 0, 1, (byte)'.',
    TabWriter.DEBUG | TabWriter.ALIGN_RIGHT);

w.write("a\tb\tc\n".getBytes(StandardCharsets.UTF_8));
w.write("aa\tbb\tcc\n".getBytes(StandardCharsets.UTF_8));
w.flush();

// Output:
// ....a|..b|c
// ...aa|.bb|cc
```

## API

### Constructor

```java
TabWriter w = new TabWriter();
```

### Initialization

```java
TabWriter init(OutputStream output, int minwidth, int tabwidth,
               int padding, byte padchar, int flags)
```

**Parameters:**
- `output`: The output stream to write formatted text to
- `minwidth`: Minimal cell width including any padding
- `tabwidth`: Width of tab characters (equivalent number of spaces)
- `padding`: Padding added to a cell before computing its width
- `padchar`: ASCII char used for padding (e.g., `' '`, `'.'`, `'\t'`)
- `flags`: Formatting control flags (can be combined with bitwise OR)

**Flags:**
- `TabWriter.FILTER_HTML` - Ignore HTML tags and treat entities as single characters
- `TabWriter.STRIP_ESCAPE` - Strip escape characters from output
- `TabWriter.ALIGN_RIGHT` - Right-align cell content (default is left-align)
- `TabWriter.DISCARD_EMPTY_COLUMNS` - Remove empty columns from output
- `TabWriter.TAB_INDENT` - Use tabs for indentation of leading empty cells
- `TabWriter.DEBUG` - Print vertical bars between columns for debugging

### Methods

```java
int write(byte[] data) throws IOException
int write(byte[] data, int off, int len) throws IOException
void flush() throws IOException
```

### Static Factory Method

```java
static TabWriter newWriter(OutputStream output, int minwidth, int tabwidth,
                          int padding, byte padchar, int flags)
```

## Building

### With Maven

```bash
mvn clean package
mvn test
```

### Without Maven (using javac)

```bash
# Compile main class
javac -d target/classes src/main/java/com/tabwriter/TabWriter.java

# Compile and run simple tests
javac -cp target/classes -d target/test-classes src/test/java/com/tabwriter/SimpleTest.java
java -cp target/classes:target/test-classes com.tabwriter.SimpleTest
```

## Running Tests

The project includes comprehensive tests ported from the original Go implementation:

```bash
# Run simple standalone tests (no dependencies)
java -cp target/classes:target/test-classes com.tabwriter.SimpleTest

# Run full JUnit test suite (requires JUnit 5)
mvn test
```

## Algorithm

This implementation uses the **Elastic Tabstops** algorithm described at:
http://nickgravgaard.com/elastictabstops/index.html

The key insight is that tab-terminated cells in contiguous lines constitute a column. The writer inserts padding as needed to make all cells in a column have the same width.

## Differences from Go Implementation

1. **Language-specific adaptations:**
   - Uses `OutputStream` instead of Go's `io.Writer`
   - Throws `IOException` instead of returning error values
   - Uses Java's UTF-8 handling instead of Go's `utf8.RuneCount`

2. **Internal error handling:**
   - Uses exceptions instead of panic/recover
   - Wraps IO errors in custom `OSError` type internally

3. **API conventions:**
   - Method names follow Java conventions (camelCase)
   - Constants use ALL_CAPS naming

## License

This is a port of the Go standard library's text/tabwriter package.

Original Go code:
- Copyright 2009 The Go Authors. All rights reserved.
- Licensed under BSD-style license

## Credits

- Original Go implementation by The Go Authors
- Ported to Java from Go 1.21+ source code
- Based on the Elastic Tabstops algorithm by Nick Gravgaard
