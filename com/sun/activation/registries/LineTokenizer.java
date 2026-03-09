package com.sun.activation.registries;

import java.util.NoSuchElementException;
import java.util.Vector;

class LineTokenizer {
   private int currentPosition;
   private int maxPosition;
   private String str;
   private Vector stack = new Vector();
   private static final String singles = "=";

   public LineTokenizer(String var1) {
      this.currentPosition = 0;
      this.str = var1;
      this.maxPosition = var1.length();
   }

   public boolean hasMoreTokens() {
      if (this.stack.size() > 0) {
         return true;
      } else {
         this.skipWhiteSpace();
         return this.currentPosition < this.maxPosition;
      }
   }

   public String nextToken() {
      int var1 = this.stack.size();
      if (var1 > 0) {
         String var8 = (String)this.stack.elementAt(var1 - 1);
         this.stack.removeElementAt(var1 - 1);
         return var8;
      } else {
         this.skipWhiteSpace();
         if (this.currentPosition >= this.maxPosition) {
            throw new NoSuchElementException();
         } else {
            int var2 = this.currentPosition;
            char var3 = this.str.charAt(var2);
            if (var3 == '"') {
               this.currentPosition++;
               boolean var4 = false;

               while (this.currentPosition < this.maxPosition) {
                  var3 = this.str.charAt(this.currentPosition++);
                  if (var3 == '\\') {
                     this.currentPosition++;
                     var4 = true;
                  } else if (var3 == '"') {
                     String var5;
                     if (var4) {
                        StringBuffer var6 = new StringBuffer();

                        for (int var7 = var2 + 1; var7 < this.currentPosition - 1; var7++) {
                           var3 = this.str.charAt(var7);
                           if (var3 != '\\') {
                              var6.append(var3);
                           }
                        }

                        var5 = var6.toString();
                     } else {
                        var5 = this.str.substring(var2 + 1, this.currentPosition - 1);
                     }

                     return var5;
                  }
               }
            } else if ("=".indexOf(var3) >= 0) {
               this.currentPosition++;
            } else {
               while (
                  this.currentPosition < this.maxPosition
                     && "=".indexOf(this.str.charAt(this.currentPosition)) < 0
                     && !Character.isWhitespace(this.str.charAt(this.currentPosition))
               ) {
                  this.currentPosition++;
               }
            }

            return this.str.substring(var2, this.currentPosition);
         }
      }
   }

   public void pushToken(String var1) {
      this.stack.addElement(var1);
   }

   private void skipWhiteSpace() {
      while (this.currentPosition < this.maxPosition && Character.isWhitespace(this.str.charAt(this.currentPosition))) {
         this.currentPosition++;
      }
   }
}
