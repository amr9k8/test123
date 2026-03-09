package com.adventnet.tools.update.installer;

import java.io.BufferedOutputStream;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;

public class ConsoleOut {
   public static PrintStream out;

   public static void print(String msg) {
      out.print(msg);
   }

   public static void println(String msg) {
      out.println(msg);
   }

   static {
      FileOutputStream fdOut = new FileOutputStream(FileDescriptor.out);
      out = new PrintStream(new BufferedOutputStream(fdOut), true);
   }
}
