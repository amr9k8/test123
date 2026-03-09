package com.adventnet.tools.prevalent;

public final class Encode {
   private static String INITIAL_STRING = "abcdefghijklmnopqrstuvwxyz0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ-.@_";
   private static char[] CHAR_MAP = new char[]{
      'X',
      'Q',
      'Y',
      'G',
      'v',
      'F',
      'i',
      'C',
      '8',
      'J',
      'y',
      'L',
      'm',
      'N',
      'j',
      'H',
      'q',
      'R',
      's',
      '4',
      'K',
      '3',
      'v',
      '2',
      'k',
      '9',
      '0',
      '1',
      'W',
      'V',
      'T',
      '5',
      '6',
      'i',
      'E',
      'Z',
      'A',
      'b',
      'P',
      'd',
      'g',
      'f',
      'D',
      'h',
      'j',
      'S',
      'z',
      'l',
      'M',
      'n',
      'O',
      'p',
      'B',
      'r',
      'o',
      't',
      'w',
      'e',
      'a',
      'x',
      'c',
      'u',
      'U',
      'I',
      'a',
      '7'
   };

   private Encode() {
   }

   public static String getKey(
      String user,
      String company,
      String emailId,
      String mac,
      String expiryDate,
      String noOfDays,
      String licenseType,
      String productName,
      String productVersion,
      String productLType,
      String categoryType
   ) {
      return makeIt(
         user,
         company,
         emailId,
         mac,
         expiryDate,
         noOfDays,
         licenseType,
         productName,
         productVersion,
         productLType,
         categoryType,
         null,
         null,
         null,
         null,
         null,
         null,
         null
      );
   }

   public static String getKey(
      String user,
      String company,
      String emailId,
      String mac,
      String expiryDate,
      String noOfDays,
      String licenseType,
      String productName,
      String productVersion,
      String productLType,
      String categoryType,
      String noOfRTLicense,
      String emailRestrict,
      String generatedDate
   ) {
      return makeIt(
         user,
         company,
         emailId,
         mac,
         expiryDate,
         noOfDays,
         licenseType,
         productName,
         productVersion,
         productLType,
         categoryType,
         noOfRTLicense,
         emailRestrict,
         generatedDate,
         null,
         null,
         null,
         null
      );
   }

   public static String getKey(
      String user,
      String company,
      String email,
      String mac,
      String expiryDate,
      String numberOfDays,
      String userType,
      String pName,
      String pVersion,
      String licType,
      String catType,
      String noOfRuntimeLicense,
      String restrictEmail,
      String currentDateString,
      String maxTrialPeriod,
      String trialMacPolicy
   ) {
      return makeIt(
         user,
         company,
         email,
         mac,
         expiryDate,
         numberOfDays,
         userType,
         pName,
         pVersion,
         licType,
         catType,
         noOfRuntimeLicense,
         restrictEmail,
         currentDateString,
         maxTrialPeriod,
         trialMacPolicy,
         null,
         null
      );
   }

   public static String getKey(
      String user,
      String company,
      String email,
      String mac,
      String expiryDate,
      String numberOfDays,
      String userType,
      String pName,
      String pVersion,
      String licType,
      String catType,
      String noOfRuntimeLicense,
      String restrictEmail,
      String currentDateString,
      String maxTrialPeriod,
      String trialMacPolicy,
      String noAllowed,
      String expiryRelative
   ) {
      return makeIt(
         user,
         company,
         email,
         mac,
         expiryDate,
         numberOfDays,
         userType,
         pName,
         pVersion,
         licType,
         catType,
         noOfRuntimeLicense,
         restrictEmail,
         currentDateString,
         maxTrialPeriod,
         trialMacPolicy,
         noAllowed,
         expiryRelative
      );
   }

   private static String makeIt(
      String userName,
      String companyName,
      String mail,
      String macAdd,
      String expDate,
      String days,
      String type,
      String pName,
      String version,
      String productLicType,
      String productCatType,
      String noOfRTLicense,
      String emailRestrict,
      String generatedDate,
      String maxEvalPeriod,
      String evalMacPolicy,
      String numberAllowed,
      String expiryRelative
   ) {
      StringBuffer strBuff = new StringBuffer();
      if (userName != null) {
         strBuff.append(swap(userName));
      }

      if (companyName != null) {
         strBuff.append(mapByChar(companyName));
      }

      if (mail != null) {
         strBuff.append(mapByChar(mail));
      }

      if (macAdd != null) {
         strBuff.append(mapByChar(macAdd));
      }

      if (expDate != null) {
         strBuff.append(swap(expDate));
      }

      if (days != null) {
         strBuff.append(swap(days));
      }

      if (type != null) {
         strBuff.append(mapByChar(type));
      }

      if (pName != null) {
         strBuff.append(mapByChar(pName));
      }

      if (version != null) {
         strBuff.append(swap(version));
      }

      if (productLicType != null) {
         strBuff.append(mapByChar(productLicType));
      }

      if (productCatType != null) {
         strBuff.append(mapByChar(productCatType));
      }

      if (noOfRTLicense != null) {
         strBuff.append(mapByChar(noOfRTLicense));
      }

      if (emailRestrict != null) {
         strBuff.append(mapByChar(emailRestrict));
      }

      if (numberAllowed != null) {
         strBuff.append(mapByChar(numberAllowed));
      }

      if (expiryRelative != null) {
         strBuff.append(mapByChar(expiryRelative));
      }

      if (generatedDate != null) {
         strBuff.append(mapByChar(generatedDate));
      }

      if (maxEvalPeriod != null) {
         strBuff.append(mapByChar(maxEvalPeriod));
      }

      if (evalMacPolicy != null) {
         strBuff.append(mapByChar(evalMacPolicy));
      }

      strBuff.reverse();
      String temp = strBuff.toString();
      String hash = String.valueOf(temp.hashCode());
      int len = hash.length();
      strBuff.append(hash.charAt(len - 3));
      return Heraldry.getString(strBuff.toString());
   }

   public static String swap(String str) {
      char[] b = str.toCharArray();
      int len = b.length;
      char[] ret = new char[len];

      for (int i = 0; i < len; i += 2) {
         if (i + 1 < len) {
            ret[i] = b[i + 1];
            ret[i + 1] = b[i];
         } else {
            ret[i] = b[i];
         }
      }

      return reverse(ret);
   }

   public static int[] shiftBytes(String str) {
      char[] by = str.toCharArray();
      int len = by.length;
      int[] ret = new int[len];

      for (int i = 0; i < len; i++) {
         ret[i] = by[i] << 1;
      }

      return ret;
   }

   public static char[] revShiftBytes(int[] by) {
      int len = by.length;
      char[] ret = new char[len];

      for (int i = 0; i < len; i++) {
         ret[i] = (char)(by[i] >> 1);
      }

      return ret;
   }

   public static String getFinalKey(StringBuffer keyBuffer) {
      return mapByChar(keyBuffer.toString());
   }

   public static String mapByChar(String str) {
      char[] b = str.toCharArray();
      int len = b.length;
      char[] ret = new char[len];

      for (int i = 0; i < len; i++) {
         char ch = b[i];
         int index = INITIAL_STRING.indexOf(ch);
         if (index == -1) {
            ret[i] = 's';
         } else {
            ret[i] = CHAR_MAP[index];
         }
      }

      return reverse(ret);
   }

   private static String reverse(char[] arr) {
      String ss = new String(arr);
      StringBuffer sb = new StringBuffer();
      sb.append(ss);
      return sb.reverse().toString();
   }

   private static int hashCode(String s) {
      int h = 0;
      int off = 0;
      char[] val = s.toCharArray();
      int len = s.length();

      for (int i = 0; i < len; i++) {
         h = 31 * h + val[off++];
      }

      return h;
   }
}
