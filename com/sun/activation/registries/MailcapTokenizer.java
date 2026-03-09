package com.sun.activation.registries;

public class MailcapTokenizer {
   public static final int UNKNOWN_TOKEN = 0;
   public static final int START_TOKEN = 1;
   public static final int STRING_TOKEN = 2;
   public static final int EOI_TOKEN = 5;
   public static final int SLASH_TOKEN = 47;
   public static final int SEMICOLON_TOKEN = 59;
   public static final int EQUALS_TOKEN = 61;
   private String data;
   private int dataIndex;
   private int dataLength;
   private int currentToken;
   private String currentTokenValue;
   private boolean isAutoquoting;
   private char autoquoteChar;

   public MailcapTokenizer(String var1) {
      this.data = var1;
      this.dataIndex = 0;
      this.dataLength = var1.length();
      this.currentToken = 1;
      this.currentTokenValue = "";
      this.isAutoquoting = false;
      this.autoquoteChar = ';';
   }

   private static String fixEscapeSequences(String var0) {
      int var1 = var0.length();
      StringBuffer var2 = new StringBuffer();
      var2.ensureCapacity(var1);

      for (int var3 = 0; var3 < var1; var3++) {
         char var4 = var0.charAt(var3);
         if (var4 != '\\') {
            var2.append(var4);
         } else if (var3 < var1 - 1) {
            char var5 = var0.charAt(var3 + 1);
            var2.append(var5);
            var3++;
         } else {
            var2.append(var4);
         }
      }

      return var2.toString();
   }

   public int getCurrentToken() {
      return this.currentToken;
   }

   public String getCurrentTokenValue() {
      return this.currentTokenValue;
   }

   public static boolean isAutoquoteSpecialChar(char var0) {
      boolean var1 = false;
      switch (var0) {
         case ';':
         case '=':
            var1 = true;
         case '<':
         default:
            return var1;
      }
   }

   public static boolean isControlChar(char var0) {
      return Character.isISOControl(var0);
   }

   public static boolean isSpecialChar(char var0) {
      boolean var1 = false;
      switch (var0) {
         case '"':
         case '(':
         case ')':
         case ',':
         case '/':
         case ':':
         case ';':
         case '<':
         case '=':
         case '>':
         case '?':
         case '@':
         case '[':
         case '\\':
         case ']':
            var1 = true;
         default:
            return var1;
      }
   }

   public static boolean isStringTokenChar(char var0) {
      return !isSpecialChar(var0) && !isControlChar(var0) && !isWhiteSpaceChar(var0);
   }

   public static boolean isWhiteSpaceChar(char var0) {
      return Character.isWhitespace(var0);
   }

   public static String nameForToken(int var0) {
      String var1 = "really unknown";
      switch (var0) {
         case 0:
            var1 = "unknown";
            break;
         case 1:
            var1 = "start";
            break;
         case 2:
            var1 = "string";
            break;
         case 5:
            var1 = "EOI";
            break;
         case 47:
            var1 = "'/'";
            break;
         case 59:
            var1 = "';'";
            break;
         case 61:
            var1 = "'='";
      }

      return var1;
   }

   public int nextToken() {
      if (this.dataIndex >= this.dataLength) {
         this.currentToken = 5;
         this.currentTokenValue = null;
      } else {
         while (this.dataIndex < this.dataLength && isWhiteSpaceChar(this.data.charAt(this.dataIndex))) {
            this.dataIndex++;
         }

         if (this.dataIndex < this.dataLength) {
            char var1 = this.data.charAt(this.dataIndex);
            if (this.isAutoquoting) {
               if (!isAutoquoteSpecialChar(var1)) {
                  this.processAutoquoteToken();
               } else if (var1 != ';' && var1 != '=') {
                  this.currentToken = 0;
                  this.currentTokenValue = new Character(var1).toString();
                  this.dataIndex++;
               } else {
                  this.currentToken = var1;
                  this.currentTokenValue = new Character(var1).toString();
                  this.dataIndex++;
               }
            } else if (isStringTokenChar(var1)) {
               this.processStringToken();
            } else if (var1 != '/' && var1 != ';' && var1 != '=') {
               this.currentToken = 0;
               this.currentTokenValue = new Character(var1).toString();
               this.dataIndex++;
            } else {
               this.currentToken = var1;
               this.currentTokenValue = new Character(var1).toString();
               this.dataIndex++;
            }
         } else {
            this.currentToken = 5;
            this.currentTokenValue = null;
         }
      }

      return this.currentToken;
   }

   private void processAutoquoteToken() {
      int var1 = this.dataIndex;
      boolean var2 = false;

      while (this.dataIndex < this.dataLength && !var2) {
         char var3 = this.data.charAt(this.dataIndex);
         if (var3 != this.autoquoteChar) {
            this.dataIndex++;
         } else {
            var2 = true;
         }
      }

      this.currentToken = 2;
      this.currentTokenValue = fixEscapeSequences(this.data.substring(var1, this.dataIndex));
   }

   private void processStringToken() {
      int var1 = this.dataIndex;

      while (this.dataIndex < this.dataLength && isStringTokenChar(this.data.charAt(this.dataIndex))) {
         this.dataIndex++;
      }

      this.currentToken = 2;
      this.currentTokenValue = this.data.substring(var1, this.dataIndex);
   }

   public void setAutoquoteChar(char var1) {
      this.autoquoteChar = var1;
   }

   public void setIsAutoquoting(boolean var1) {
      this.isAutoquoting = var1;
   }
}
