package com.adventnet.rss.xml;

import java.io.EOFException;
import java.io.RandomAccessFile;

class XMLEscapeInserter {
   public XMLEscapeInserter() {
   }

   public static void readAndInsertEscapes(String fileName) throws Exception {
      RandomAccessFile file = new RandomAccessFile(fileName, "rw");
      StringBuffer buff = new StringBuffer();
      byte b = -1;

      try {
         while ((b = file.readByte()) != -1) {
            buff.append((char)b);
         }
      } catch (EOFException var5) {
      }

      writeModifiedToFile(fileName, insertEscapes(buff));
      file.close();
   }

   public static String insertEscapes(StringBuffer withoutEscapes) {
      int index = 0;
      int forTab = 0;

      while ((index = withoutEscapes.toString().indexOf("><", index)) != -1) {
         withoutEscapes.insert(index + 1, "\n");
      }

      return withoutEscapes.toString();
   }

   public static void writeModifiedToFile(String fileName, String modifiedStr) throws Exception {
      RandomAccessFile file = new RandomAccessFile(fileName, "rw");
      file.writeBytes(modifiedStr);
      file.close();
   }

   public static StringBuffer insertTabs(StringBuffer buff) {
      int index = 0;
      int forTab = 0;
      index = buff.toString().indexOf("\n<", 0);

      while ((index = buff.toString().indexOf("\n<", index + 1)) != -1) {
         int j = 0;
         int k = 0;
         int prevIndex = 0;
         forTab++;
         if (buff.toString().indexOf("\n</", prevIndex + 1) == -1) {
            forTab--;
         }

         buff = insertTabs(buff, index + 1, forTab);
         if ((j = buff.toString().indexOf("/>\n", index + 1)) != -1 && j < buff.toString().indexOf("\n", index + 1)) {
            forTab--;
            if ((k = buff.toString().indexOf(">\n</", j)) != -1 && k == j + 1) {
               buff = insertTabs(buff, k + 2, forTab--);
            }
         }
      }

      return buff;
   }

   public static StringBuffer insertTabs(StringBuffer buff, int index, int forTab) {
      for (int i = 0; i < forTab; i++) {
         buff.insert(index, "    ");
      }

      return buff;
   }
}
