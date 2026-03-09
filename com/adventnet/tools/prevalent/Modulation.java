package com.adventnet.tools.prevalent;

import java.util.StringTokenizer;

public final class Modulation {
   private static Modulation key = null;

   private Modulation() {
   }

   public static Modulation getInstance() {
      if (key == null) {
         key = new Modulation();
      }

      return key;
   }

   public String getKey(String user, String company, String product, String type, String version, String mac) throws Exception {
      return this.getKey(user, company, product, type, version, null, null, mac);
   }

   public String getKey(String user, String company, String product, String type, String version, String date, String userType, String mac) throws Exception {
      user = this.processUser(user);
      company = this.processComp(company);
      char prod = this.getProduct(product);
      char pType = this.getType(type);
      char ver = this.getVersion(version);
      if (mac.equals("@@")) {
         mac = mac;
      } else {
         mac = this.getMac(mac);
      }

      if (date != null) {
         date = this.processDate(date);
      } else {
         date = "@@@";
      }

      if (userType != null) {
         if (!userType.equals("T") && !userType.equals("Trial user") && !userType.equals("TRIAL USER")) {
            userType = "@";
         } else {
            userType = "t";
         }
      } else {
         userType = "@";
      }

      return this.makeIt(user, company, prod, pType, ver, date, userType, mac);
   }

   private String processUser(String user) {
      StringBuffer returnBuff = new StringBuffer();
      int size = user.length();
      if (size <= 5) {
         int diff = 5 - size;

         for (int i = 0; i < diff; i++) {
            user = user + "@";
         }

         return user;
      } else if (size <= 10) {
         int diff = 10 - size;

         for (int i = 0; i < diff; i++) {
            user = user + "@";
         }

         for (int i = 0; i < 10; i += 2) {
            char c = user.charAt(i);
            returnBuff.append(c);
         }

         return returnBuff.toString();
      } else {
         int diff = 15 - size;

         for (int i = 0; i < diff; i++) {
            user = user + "@";
         }

         int counter = 2;

         for (int i = 0; i < 15; counter++) {
            char c = user.charAt(i);
            returnBuff.append(c);
            i += counter;
         }

         return returnBuff.toString();
      }
   }

   private String processComp(String company) {
      int size = company.length();
      if (size < 5) {
         int diff = 5 - size;

         for (int i = 0; i < diff; i++) {
            company = company + "@";
         }
      }

      StringBuffer returnBuff = new StringBuffer();
      returnBuff.append(company.charAt(1));
      returnBuff.append(company.charAt(4));
      return returnBuff.toString();
   }

   private char getProduct(String product) throws Exception {
      return this.getChar(product);
   }

   private String getMac(String mac) throws Exception {
      String str = mac;
      if (mac.length() == 1) {
         str = "0" + mac;
      }

      String str1 = str.substring(0, 1);
      String str2 = str.substring(1);
      StringBuffer array = new StringBuffer(2);
      array.append(this.getChar(String.valueOf(Integer.parseInt(str1, 16))));
      array.append(this.getChar(String.valueOf(Integer.parseInt(str2, 16))));
      return array.toString();
   }

   private char getType(String type) {
      return type == null ? '@' : type.charAt(0);
   }

   private char getVersion(String version) throws Exception {
      int i = version.indexOf(".");
      String ver = null;
      if (i != -1) {
         ver = version.substring(0, i);
      } else {
         ver = version;
      }

      if (ver.equals("4")) {
         ver = "2";
      }

      return this.getChar(ver);
   }

   private String processDate(String date) throws Exception {
      StringTokenizer st = new StringTokenizer(date, " ");
      StringBuffer returnBuff = new StringBuffer();

      while (st.hasMoreTokens()) {
         String str = st.nextToken();
         returnBuff.append(this.getChar(str));
      }

      return returnBuff.toString();
   }

   private char getChar(String s) throws Exception {
      int p = Integer.parseInt(s);
      return ChordsConts.CONTS[p];
   }

   public int getInt(char c) {
      return ChordsConts.getPos(c);
   }

   private String makeIt(String user, String company, char product, char type, char version, String date, String userType, String mac) {
      StringBuffer strBuff = new StringBuffer();
      strBuff.append(user.charAt(3));
      strBuff.append(company.charAt(1));
      strBuff.append(date);
      strBuff.append(user.charAt(4));
      strBuff.append(product);
      strBuff.append(user.charAt(0));
      strBuff.append(userType);
      strBuff.append(type);
      strBuff.append(mac);
      strBuff.append(user.charAt(2));
      strBuff.append(version);
      strBuff.append(company.charAt(0));
      strBuff.append(user.charAt(1));
      strBuff.reverse();
      String temp = strBuff.toString();
      String hc = String.valueOf(temp.hashCode());
      int l = hc.length();
      strBuff.append(hc.charAt(l - 1));
      return AString.getString(hc.charAt(l - 3) + this.processStringBuff(strBuff).toString());
   }

   private StringBuffer processStringBuff(StringBuffer strBuff) {
      StringBuffer returnStrBuff = new StringBuffer();
      int i = 0;

      while (i < strBuff.length()) {
         returnStrBuff.append((char)(~(~strBuff.charAt(i++) + 5)));
      }

      return returnStrBuff;
   }

   public String getOldKey(String user, String company, String product, String version, int type, int node) {
      return this.encode(user, company, product, version, type, node);
   }

   private String encode(String user, String company, String product, String version, int type, int node) {
      StringBuffer encryptedString = new StringBuffer();
      StringBuffer addedString = new StringBuffer(this.getStringToEncrypt(user, company, product, version, type, node));
      int t_length = 13;
      int endIndex = addedString.length();

      for (int i = 0; i < endIndex; t_length -= 2) {
         encryptedString.append((char)(~(~addedString.charAt(i)) + 5));
         if (t_length > 0) {
            encryptedString.append((char)(~(~addedString.charAt(t_length)) + 5));
         }

         i += 2;
      }

      return BString.encode(encryptedString.toString());
   }

   private String getStringToEncrypt(String user, String company, String product, String version, int type, int node) {
      StringBuffer stringToEncrypt = new StringBuffer();
      String userName = user;
      int length = user.length();
      if (length >= 14) {
         for (int i = 0; i < 14; i += 2) {
            stringToEncrypt.append(userName.charAt(i));
         }
      } else if (length >= 7) {
         for (int i = 0; i < 7; i++) {
            stringToEncrypt.append(userName.charAt(i));
         }
      } else {
         stringToEncrypt.append(user);
         int padlength = 7 - length;

         for (int i = 1; i <= padlength; i++) {
            stringToEncrypt.append("@");
         }
      }

      String companyName = company;
      length = company.length();
      if (length >= 4) {
         for (int i = 0; i < 4; i += 2) {
            stringToEncrypt.append(companyName.charAt(i));
         }
      } else if (length >= 2) {
         for (int i = 0; i < 2; i++) {
            stringToEncrypt.append(companyName.charAt(i));
         }
      } else {
         stringToEncrypt.append(company);
         int padlength = 2 - length;

         for (int i = 1; i <= padlength; i++) {
            stringToEncrypt.append("@");
         }
      }

      stringToEncrypt.append(type);
      stringToEncrypt.append(node);
      String productName = product;
      length = product.length();
      if (length == 2) {
         for (int i = 0; i < 2; i++) {
            stringToEncrypt.append(productName.charAt(i));
         }
      } else if (length == 1) {
         stringToEncrypt.append("0");
         stringToEncrypt.append(product);
      }

      Long sum = new Long(this.hashCode(stringToEncrypt.toString()));
      int sumlength = sum.toString().length();
      String temp = "" + sum.toString().charAt(sumlength - 1);
      temp = temp + stringToEncrypt.toString();
      stringToEncrypt = new StringBuffer(temp);
      stringToEncrypt.append("" + sum.toString().charAt(sumlength - 2));
      return stringToEncrypt.toString();
   }

   private int hashCode(String s) {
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
