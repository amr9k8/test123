package com.adventnet.beans.rangenavigator;

import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.PlainDocument;

public class NumericTextField extends PlainDocument {
   public static final String NUMERIC = "0123456789";
   public static final String PAGE = "0123456789-";
   private String acceptedChars = null;

   public NumericTextField() {
   }

   public NumericTextField(String var1) {
      this.acceptedChars = var1;
   }

   public void insertString(int var1, String var2, AttributeSet var3) throws BadLocationException {
      if (var2 != null) {
         for (int var4 = 0; var4 < var2.length(); var4++) {
            if (this.acceptedChars.indexOf(String.valueOf(var2.charAt(var4))) == -1) {
               return;
            }
         }

         if (!this.acceptedChars.equals("0123456789-") && !this.acceptedChars.equals("0123456789--") || var2.indexOf("-") == -1 || var1 == 0) {
            if (var1 != 0 || !var2.equals("-")) {
               super.insertString(var1, var2, var3);
            }
         }
      }
   }
}
