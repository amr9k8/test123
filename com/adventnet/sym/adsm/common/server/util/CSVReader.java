package com.adventnet.sym.adsm.common.server.util;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.Reader;
import java.util.Vector;

public class CSVReader {
   private BufferedReader r;
   private final char separator;
   private final char quote;
   private final boolean allowMultiLineFields;
   private static final int EOL = 0;
   private static final int ORDINARY = 1;
   private static final int QUOTE = 2;
   private static final int SEPARATOR = 3;
   private static final int WHITESPACE = 4;
   private static final int SEEKING_START = 0;
   private static final int IN_PLAIN = 1;
   private static final int IN_QUOTED = 2;
   private static final int AFTER_END_QUOTE = 3;
   private static final int SKIPPING_TAIL = 4;
   private String line = null;
   private int lineCount = 0;
   private boolean allFieldsDone = true;
   static String lineSeparator = System.getProperty("line.separator");

   public CSVReader(Reader r, char separator, char quote, boolean allowMultiLineFields) {
      if (r instanceof BufferedReader) {
         this.r = (BufferedReader)r;
      } else {
         this.r = new BufferedReader(r);
      }

      if (this.r == null) {
         throw new IllegalArgumentException("invalid Reader");
      } else {
         this.separator = separator;
         this.quote = quote;
         this.allowMultiLineFields = allowMultiLineFields;
      }
   }

   public CSVReader(Reader r) {
      this(r, ',', '"', false);
   }

   private int categorise(char c) {
      switch (c) {
         case '\n':
            return 0;
         case '\r':
         case ' ':
         case 'ÿ':
            return 4;
         default:
            if (c == this.quote) {
               return 2;
            } else if (c == this.separator) {
               return 3;
            } else if ('!' <= c && c <= '~') {
               return 1;
            } else if (0 <= c && c <= ' ') {
               return 4;
            } else {
               return Character.isWhitespace(c) ? 4 : 1;
            }
      }
   }

   private void getLineIfNeeded() throws EOFException, IOException {
      if (this.line == null) {
         if (this.r == null) {
            throw new IllegalArgumentException("adssp.admin.policies.import_ans.invalid_csv");
         }

         this.allFieldsDone = false;
         this.line = this.r.readLine();
         if (this.line == null) {
            throw new EOFException();
         }

         this.line = this.line + '\n';
         this.lineCount++;
      }
   }

   public Vector getAllFieldsInLine(int length) throws EOFException, IOException {
      Vector fields = new Vector();

      while (length > 0) {
         String field = this.get();
         if (field != null && !field.isEmpty() && !field.trim().isEmpty()) {
            fields.add(field);
         }

         if (field == null) {
            break;
         }

         length--;
      }

      return fields;
   }

   public Vector getAllFieldsInLine() throws EOFException, IOException {
      Vector fields = new Vector();

      while (true) {
         String field = this.get();
         if (field == null || field == "") {
            return fields;
         }

         fields.add(field);
      }
   }

   public String get() throws EOFException, IOException {
      StringBuffer field = new StringBuffer(this.allowMultiLineFields ? 512 : 64);
      int state = 0;

      label75:
      while (true) {
         this.getLineIfNeeded();

         for (int i = 0; i < this.line.length(); i++) {
            char c = this.line.charAt(i);
            int category = this.categorise(c);
            switch (state) {
               case 0:
                  switch (category) {
                     case 0:
                        if (this.allFieldsDone) {
                           this.line = null;
                           return null;
                        }

                        this.allFieldsDone = true;
                        this.line = this.line.substring(i);
                        return "";
                     case 1:
                        field.append(c);
                        state = 1;
                        continue;
                     case 2:
                        field.append(c);
                        state = 1;
                        continue;
                     case 3:
                        this.line = this.line.substring(i + 1);
                        return "";
                     case 4:
                     default:
                        continue;
                  }
               case 1:
                  switch (category) {
                     case 0:
                        this.line = this.line.substring(i);
                        this.allFieldsDone = true;
                        return field.toString().trim();
                     case 1:
                        field.append(c);
                        continue;
                     case 2:
                        field.append(c);
                        continue;
                     case 3:
                        this.line = this.line.substring(i + 1);
                        return field.toString().trim();
                     case 4:
                        field.append(' ');
                     default:
                        continue;
                  }
               case 2:
                  switch (category) {
                     case 0:
                        if (!this.allowMultiLineFields) {
                           this.allFieldsDone = true;
                           this.line = null;
                           throw new IOException("Malformed CSV stream. Missing quote (\") after field on line " + this.lineCount);
                        }

                        field.append(lineSeparator);
                        this.line = null;
                        continue label75;
                     case 1:
                     case 3:
                        field.append(c);
                        continue;
                     case 2:
                        state = 3;
                        continue;
                     case 4:
                        field.append(' ');
                     default:
                        continue;
                  }
               case 3:
                  switch (category) {
                     case 0:
                        this.line = this.line.substring(i);
                        this.allFieldsDone = true;
                        return field.toString().trim();
                     case 1:
                        this.line = null;
                        throw new IOException("Malformed CSV stream, missing separator after fieldon line " + this.lineCount);
                     case 2:
                        field.append(c);
                        state = 2;
                        continue;
                     case 3:
                        this.line = this.line.substring(i + 1);
                        return field.toString().trim();
                     case 4:
                        state = 4;
                     default:
                        continue;
                  }
               case 4:
                  switch (category) {
                     case 0:
                        this.line = this.line.substring(i);
                        this.allFieldsDone = true;
                        return field.toString().trim();
                     case 1:
                     case 2:
                        this.line = null;
                        throw new IOException("Malformed CSV stream, missing separator after field on line " + this.lineCount);
                     case 3:
                        this.line = this.line.substring(i + 1);
                        return field.toString().trim();
                     case 4:
                  }
            }
         }
      }
   }

   public void close() throws IOException {
      if (this.r != null) {
         this.r.close();
         this.r = null;
      }
   }

   static {
      if (lineSeparator == null) {
         lineSeparator = "\r012";
      }
   }
}
