package com.sun.activation.registries;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Vector;

public class MailcapFile {
   private Hashtable type_hash = null;
   private static boolean debug = false;

   static {
      try {
         debug = Boolean.getBoolean("javax.activation.debug");
      } catch (Throwable var0) {
      }
   }

   public MailcapFile() {
      if (debug) {
         System.out.println("new MailcapFile: default");
      }

      this.type_hash = new Hashtable();
   }

   public MailcapFile(InputStream var1) throws IOException {
      if (debug) {
         System.out.println("new MailcapFile: InputStream");
      }

      this.type_hash = this.createMailcapHash(new BufferedReader(new InputStreamReader(var1, "iso-8859-1")));
   }

   public MailcapFile(String var1) throws IOException {
      if (debug) {
         System.out.println("new MailcapFile: file " + var1);
      }

      FileReader var2 = null;

      try {
         var2 = new FileReader(var1);
         this.type_hash = this.createMailcapHash(new BufferedReader(var2));
      } finally {
         if (var2 != null) {
            try {
               var2.close();
            } catch (IOException var8) {
            }
         }
      }
   }

   public void appendToMailcap(String var1) {
      if (debug) {
         System.out.println("appendToMailcap: " + var1);
      }

      try {
         this.parse(new StringReader(var1), this.type_hash);
      } catch (IOException var2) {
      }
   }

   private Hashtable createMailcapHash(Reader var1) throws IOException {
      Hashtable var2 = new Hashtable();
      this.parse(var1, var2);
      return var2;
   }

   public Hashtable getMailcapList(String var1) {
      Hashtable var2 = null;
      Object var3 = null;
      var2 = (Hashtable)this.type_hash.get(var1);
      int var4 = var1.indexOf(47);
      String var5 = var1.substring(0, var4 + 1) + "*";
      var3 = (Hashtable)this.type_hash.get(var5);
      if (var3 != null) {
         if (var2 != null) {
            var2 = this.mergeResults(var2, (Hashtable)var3);
         } else {
            var2 = (Hashtable)var3;
         }
      }

      return var2;
   }

   private Hashtable mergeResults(Hashtable var1, Hashtable var2) {
      Enumeration var3 = var2.keys();
      Hashtable var4 = (Hashtable)var1.clone();

      while (var3.hasMoreElements()) {
         String var5 = (String)var3.nextElement();
         Vector var6 = (Vector)var4.get(var5);
         if (var6 == null) {
            var4.put(var5, var2.get(var5));
         } else {
            Vector var7 = (Vector)var2.get(var5);
            Enumeration var8 = var7.elements();
            var6 = (Vector)var6.clone();
            var4.put(var5, var6);

            while (var8.hasMoreElements()) {
               var6.addElement(var8.nextElement());
            }
         }
      }

      return var4;
   }

   private void parse(Reader var1, Hashtable var2) throws IOException {
      BufferedReader var3 = new BufferedReader(var1);
      String var4 = null;
      String var5 = null;

      while ((var4 = var3.readLine()) != null) {
         var4 = var4.trim();

         try {
            if (var4.charAt(0) != '#') {
               if (var4.charAt(var4.length() - 1) == '\\') {
                  if (var5 != null) {
                     var5 = var5 + var4.substring(0, var4.length() - 1);
                  } else {
                     var5 = var4.substring(0, var4.length() - 1);
                  }
               } else if (var5 != null) {
                  var5 = var5 + var4;

                  try {
                     parseLine(var5, var2);
                  } catch (MailcapParseException var7) {
                  }

                  var5 = null;
               } else {
                  try {
                     parseLine(var4, var2);
                  } catch (MailcapParseException var6) {
                  }
               }
            }
         } catch (StringIndexOutOfBoundsException var8) {
         }
      }
   }

   protected static void parseLine(String var0, Hashtable var1) throws MailcapParseException, IOException {
      MailcapTokenizer var2 = new MailcapTokenizer(var0);
      var2.setIsAutoquoting(false);
      String var3 = "";
      String var4 = "*";
      String var5 = "";
      if (debug) {
         System.out.println("parse: " + var0);
      }

      int var6 = var2.nextToken();
      var5 = var5.concat(var2.getCurrentTokenValue());
      if (var6 != 2) {
         reportParseError(2, var6, var2.getCurrentTokenValue());
      }

      var3 = var2.getCurrentTokenValue().toLowerCase();
      var6 = var2.nextToken();
      var5 = var5.concat(var2.getCurrentTokenValue());
      if (var6 != 47 && var6 != 59) {
         reportParseError(47, 59, var6, var2.getCurrentTokenValue());
      }

      if (var6 == 47) {
         var6 = var2.nextToken();
         var5 = var5.concat(var2.getCurrentTokenValue());
         if (var6 != 2) {
            reportParseError(2, var6, var2.getCurrentTokenValue());
         }

         var4 = var2.getCurrentTokenValue().toLowerCase();
         var6 = var2.nextToken();
         var5 = var5.concat(var2.getCurrentTokenValue());
      }

      if (debug) {
         System.out.println("  Type: " + var3 + "/" + var4);
      }

      Hashtable var7 = (Hashtable)var1.get(var3 + "/" + var4);
      if (var7 == null) {
         var7 = new Hashtable();
         var1.put(var3 + "/" + var4, var7);
      }

      if (var6 != 59) {
         reportParseError(59, var6, var2.getCurrentTokenValue());
      }

      var2.setIsAutoquoting(true);
      var6 = var2.nextToken();
      var2.setIsAutoquoting(false);
      var5 = var5.concat(var2.getCurrentTokenValue());
      if (var6 != 2 && var6 != 59) {
         reportParseError(2, 59, var6, var2.getCurrentTokenValue());
      }

      if (var6 != 59) {
         var6 = var2.nextToken();
      }

      if (var6 == 59) {
         do {
            var6 = var2.nextToken();
            if (var6 != 2) {
               reportParseError(2, var6, var2.getCurrentTokenValue());
            }

            String var8 = var2.getCurrentTokenValue().toLowerCase();
            var6 = var2.nextToken();
            if (var6 != 61 && var6 != 59 && var6 != 5) {
               reportParseError(61, 59, 5, var6, var2.getCurrentTokenValue());
            }

            if (var6 == 61) {
               var2.setIsAutoquoting(true);
               var6 = var2.nextToken();
               var2.setIsAutoquoting(false);
               if (var6 != 2) {
                  reportParseError(2, var6, var2.getCurrentTokenValue());
               }

               String var9 = var2.getCurrentTokenValue();
               if (var8.startsWith("x-java-")) {
                  String var10 = var8.substring(7);
                  if (debug) {
                     System.out.println("    Command: " + var10 + ", Class: " + var9);
                  }

                  Vector var11 = (Vector)var7.get(var10);
                  if (var11 == null) {
                     var11 = new Vector();
                     var7.put(var10, var11);
                  }

                  var11.insertElementAt(var9, 0);
               }

               var6 = var2.nextToken();
            }
         } while (var6 == 59);
      } else if (var6 != 5) {
         reportParseError(5, 59, var6, var2.getCurrentTokenValue());
      }
   }

   protected static void reportParseError(int var0, int var1, int var2, int var3, String var4) throws MailcapParseException {
      if (debug) {
         System.out
            .println(
               "PARSE ERROR: Encountered a "
                  + MailcapTokenizer.nameForToken(var3)
                  + " token ("
                  + var4
                  + ") while expecting a "
                  + MailcapTokenizer.nameForToken(var0)
                  + ", a "
                  + MailcapTokenizer.nameForToken(var1)
                  + ", or a "
                  + MailcapTokenizer.nameForToken(var2)
                  + " token."
            );
      }

      throw new MailcapParseException(
         "Encountered a "
            + MailcapTokenizer.nameForToken(var3)
            + " token ("
            + var4
            + ") while expecting a "
            + MailcapTokenizer.nameForToken(var0)
            + ", a "
            + MailcapTokenizer.nameForToken(var1)
            + ", or a "
            + MailcapTokenizer.nameForToken(var2)
            + " token."
      );
   }

   protected static void reportParseError(int var0, int var1, int var2, String var3) throws MailcapParseException {
      throw new MailcapParseException(
         "Encountered a "
            + MailcapTokenizer.nameForToken(var2)
            + " token ("
            + var3
            + ") while expecting a "
            + MailcapTokenizer.nameForToken(var0)
            + " or a "
            + MailcapTokenizer.nameForToken(var1)
            + " token."
      );
   }

   protected static void reportParseError(int var0, int var1, String var2) throws MailcapParseException {
      throw new MailcapParseException(
         "Encountered a " + MailcapTokenizer.nameForToken(var1) + " token (" + var2 + ") while expecting a " + MailcapTokenizer.nameForToken(var0) + " token."
      );
   }
}
