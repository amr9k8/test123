package com.adventnet.iam.security;

import org.w3c.dom.Element;

public class EncryptedValueRule extends ParameterRule {
   private String regex;
   private int minLength = 0;
   private int maxLength = 100;

   public EncryptedValueRule(Element element) {
      this.regex = element.getAttribute("regex");
      String minLen = element.getAttribute("min-len");
      if (SecurityUtil.isValid(minLen)) {
         this.setMinLength(Integer.parseInt(minLen));
      }

      String maxLen = element.getAttribute("max-len");
      if (SecurityUtil.isValid(maxLen)) {
         this.setMaxLength(Integer.parseInt(maxLen));
      }
   }

   @Override
   public int getMinLength() {
      return this.minLength;
   }

   @Override
   public void setMinLength(int minLength) {
      this.minLength = minLength;
   }

   @Override
   public int getMaxLength() {
      return this.maxLength;
   }

   @Override
   public void setMaxLength(int maxLength) {
      this.maxLength = maxLength;
   }
}
