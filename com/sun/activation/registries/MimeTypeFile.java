package com.sun.activation.registries;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.util.Hashtable;
import java.util.StringTokenizer;

public class MimeTypeFile {
   private String fname = null;
   private Hashtable type_hash = new Hashtable();
   private static boolean DEBUG = false;

   public MimeTypeFile() {
   }

   public MimeTypeFile(InputStream var1) throws IOException {
      this.parse(new BufferedReader(new InputStreamReader(var1, "iso-8859-1")));
   }

   public MimeTypeFile(String var1) throws IOException {
      Object var2 = null;
      InputStreamReader var3 = null;
      this.fname = var1;
      var2 = new File(this.fname);
      var3 = new FileReader((File)var2);

      try {
         this.parse(new BufferedReader(var3));
      } finally {
         try {
            var3.close();
         } catch (IOException var9) {
         }
      }
   }

   public void appendToRegistry(String var1) {
      try {
         this.parse(new BufferedReader(new StringReader(var1)));
      } catch (IOException var2) {
      }
   }

   public String getMIMETypeString(String var1) {
      MimeTypeEntry var2 = this.getMimeTypeEntry(var1);
      return var2 != null ? var2.getMIMEType() : null;
   }

   public MimeTypeEntry getMimeTypeEntry(String var1) {
      return (MimeTypeEntry)this.type_hash.get(var1);
   }

   public static void main(String[] var0) throws Exception {
      DEBUG = true;
      MimeTypeFile var1 = new MimeTypeFile(var0[0]);
      System.out.println("ext " + var0[1] + " type " + var1.getMIMETypeString(var0[1]));
      System.exit(0);
   }

   private void parse(BufferedReader var1) throws IOException {
      Object var2 = null;
      String var3 = null;

      while ((var2 = var1.readLine()) != null) {
         if (var3 == null) {
            var3 = (String)var2;
         } else {
            var3 = var3 + var2;
         }

         int var4 = var3.length();
         if (var3.length() > 0 && var3.charAt(var4 - 1) == '\\') {
            var3 = var3.substring(0, var4 - 1);
         } else {
            this.parseEntry(var3);
            var3 = null;
         }
      }

      if (var3 != null) {
         this.parseEntry(var3);
      }
   }

   private void parseEntry(String var1) {
      String var2 = null;
      Object var3 = null;
      var1 = var1.trim();
      if (var1.length() != 0) {
         if (var1.charAt(0) != '#') {
            if (var1.indexOf(61) > 0) {
               LineTokenizer var4 = new LineTokenizer(var1);

               while (var4.hasMoreTokens()) {
                  String var5 = var4.nextToken();
                  String var6 = null;
                  if (var4.hasMoreTokens() && var4.nextToken().equals("=") && var4.hasMoreTokens()) {
                     var6 = var4.nextToken();
                  }

                  if (var6 == null) {
                     System.err.println("Bad .mime.types entry: " + var1);
                     return;
                  }

                  if (var5.equals("type")) {
                     var2 = var6;
                  } else if (var5.equals("exts")) {
                     StringTokenizer var7 = new StringTokenizer(var6, ",");

                     while (var7.hasMoreTokens()) {
                        var3 = var7.nextToken();
                        MimeTypeEntry var8 = new MimeTypeEntry(var2, (String)var3);
                        this.type_hash.put(var3, var8);
                        if (DEBUG) {
                           System.out.println("Added: " + var8.toString());
                        }
                     }
                  }
               }
            } else {
               StringTokenizer var13 = new StringTokenizer(var1);
               int var14 = var13.countTokens();
               if (var14 == 0) {
                  return;
               }

               var2 = var13.nextToken();

               while (var13.hasMoreTokens()) {
                  Object var15 = null;
                  var3 = var13.nextToken();
                  var15 = new MimeTypeEntry(var2, (String)var3);
                  this.type_hash.put(var3, var15);
                  if (DEBUG) {
                     System.out.println("Added: " + ((MimeTypeEntry)var15).toString());
                  }
               }
            }
         }
      }
   }
}
