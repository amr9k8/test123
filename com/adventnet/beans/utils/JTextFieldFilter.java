package com.adventnet.beans.utils;

import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.PlainDocument;
import javax.swing.text.AbstractDocument.DefaultDocumentEvent;

public class JTextFieldFilter extends PlainDocument {
   public static final String LOWERCASE = "abcdefghijklmnopqrstuvwxyz";
   public static final String UPPERCASE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
   public static final String ALPHA = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
   public static final String NUMERIC = "0123456789";
   public static final String FLOAT = "0123456789.";
   public static final String ALPHA_NUMERIC = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
   public static final String DBCHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_";
   private int maxSize = -1;
   private String defaultText;
   protected String acceptedChars = null;
   protected boolean negativeAccepted = false;

   public JTextFieldFilter() {
      this("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789");
   }

   public JTextFieldFilter(String var1) {
      this.acceptedChars = var1;
   }

   public JTextFieldFilter(String var1, int var2) {
      this.acceptedChars = var1;
      if (var2 > 0) {
         this.maxSize = var2;
      }
   }

   public JTextFieldFilter(String var1, int var2, String var3) throws BadLocationException {
      this.acceptedChars = var1;
      if (var2 > 0) {
         this.maxSize = var2;
      }

      this.defaultText = var3;
      if (this.getLength() == 0) {
         this.insertString(0, var3, null);
      }
   }

   public void setNegativeAccepted(boolean var1) {
      if (this.acceptedChars.equals("0123456789")
         || this.acceptedChars.equals("0123456789.")
         || this.acceptedChars.equals("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789")) {
         this.negativeAccepted = var1;
         this.acceptedChars = this.acceptedChars + "-";
      }
   }

   public void insertString(int var1, String var2, AttributeSet var3) throws BadLocationException {
      if (var2 != null) {
         if (this.maxSize <= 0 || this.getLength() + var2.length() < this.maxSize) {
            if (this.acceptedChars.equals("ABCDEFGHIJKLMNOPQRSTUVWXYZ")) {
               var2 = var2.toUpperCase();
            } else if (this.acceptedChars.equals("abcdefghijklmnopqrstuvwxyz")) {
               var2 = var2.toLowerCase();
            }

            for (int var4 = 0; var4 < var2.length(); var4++) {
               if (this.acceptedChars.indexOf(String.valueOf(var2.charAt(var4))) == -1) {
                  return;
               }
            }

            if (!this.acceptedChars.equals("0123456789.") && (!this.acceptedChars.equals("0123456789.-") || !this.negativeAccepted)
               || var2.indexOf(".") == -1
               || this.getText(0, this.getLength()).indexOf(".") == -1) {
               if (!this.negativeAccepted || var2.indexOf("-") == -1 || var2.indexOf("-") == 0 && var1 == 0) {
                  super.insertString(var1, var2, var3);
               }
            }
         }
      }
   }

   protected void removeUpdate(DefaultDocumentEvent var1) {
      try {
         if (var1.getOffset() == 0 && var1.getLength() == this.getLength()) {
            this.insertString(var1.getLength(), this.defaultText, null);
         }
      } catch (BadLocationException var3) {
         var3.printStackTrace();
      }

      super.removeUpdate(var1);
   }
}
