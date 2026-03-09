package com.adventnet.tools.prevalent;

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

   public static void main(String[] args) {
      print(args[0]);

      for (int i = args[0].length(); i < 50; i++) {
         print(" ");
      }

      println(args[1]);
   }

   static {
      FileOutputStream fdOut = new FileOutputStream(FileDescriptor.out);
      out = new PrintStream(new BufferedOutputStream(fdOut, 128), true);
   }
}
