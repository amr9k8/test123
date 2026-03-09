package com.adventnet.tools.update.installer;

import java.util.StringTokenizer;

public class VersionChecker {
   private final int EQUALS = 0;
   private final int GREATERTHAN = 1;
   private final int GREATERTHAN_EQUALS = 2;
   private final int LESSTHAN = 3;
   private final int LESSTHAN_EQUALS = 4;

   public boolean checkVersionCompatible(String version, String[] versions, int option) {
      StringTokenizer stoken = new StringTokenizer(version, ".");
      int tokencount = stoken.countTokens();
      String[] tokenString = new String[tokencount];
      int j = 0;
      String[] versionArray = versions;
      if (option == 0) {
         for (int i = 0; i < tokencount; i++) {
            tokenString[j] = stoken.nextToken();
            versionArray = this.getVersionPresentArray(tokenString[j], versionArray, j);
            j++;
         }

         return this.check(this.getString(version, j - 1), versionArray, j - 1, option);
      } else if (option != 4 && option != 3) {
         for (int i = 0; i < tokencount - 1; i++) {
            tokenString[j] = stoken.nextToken();
            versionArray = this.getVersionPresentArray(tokenString[j], versionArray, j);
            j++;
         }

         return this.check(this.getString(version, j), versionArray, j, option);
      } else {
         for (int i = 0; i < tokencount; i++) {
            tokenString[i] = stoken.nextToken();
         }

         int length = tokenString.length;

         for (int k = 0; k < length - 1; k++) {
            String first = tokenString[k];
            String second = tokenString[k + 1];

            try {
               int value = Integer.parseInt(second);
               if (value == 0) {
                  int val1 = Integer.parseInt(first);
                  String[] firArray = this.getVersionPresentArray(Integer.toString(val1 - 1), versionArray, j);
                  boolean firBoolean = this.check(this.getString(version, j), firArray, j, option);
                  String[] secArray = this.getVersionPresentArray(first, versionArray, j);
                  boolean secBoolean = this.check(this.getString(version, j + 1), secArray, j + 1, option);
                  if (!firBoolean && !secBoolean) {
                     return false;
                  }

                  return true;
               }

               versionArray = this.getVersionPresentArray(first, versionArray, j);
               j++;
            } catch (Exception var19) {
               var19.printStackTrace();
            }
         }

         return this.check(this.getString(version, j), versionArray, j, option);
      }
   }

   private boolean check(String str, String[] list, int val, int option) {
      int size = list.length;
      int k = 0;

      try {
         k = Integer.parseInt(str);
      } catch (Exception var14) {
         int ii = str.indexOf(".");
         if (ii != -1) {
            k = Integer.parseInt(str.substring(0, ii));
         }
      }

      for (int i = 0; i < size; i++) {
         String stri = this.getString(list[i], val);
         int j = 0;

         try {
            j = Integer.parseInt(stri);
         } catch (Exception var13) {
            int ii = stri.indexOf(".");
            int test = 0;
            if (ii != -1) {
               test = Integer.parseInt(stri.substring(0, ii));
            }

            if (test == k) {
               j = test + 1;
            } else {
               j = test;
            }
         }

         if (option == 0) {
            if (j == k) {
               return true;
            }
         } else if (option == 1) {
            if (j > k) {
               return true;
            }
         } else if (option == 2) {
            if (j >= k) {
               return true;
            }
         } else if (option == 3) {
            if (j < k) {
               return true;
            }
         } else if (option == 4 && j <= k) {
            return true;
         }
      }

      return false;
   }

   private String getString(String str, int len) {
      String s1 = str;
      if (len == 0) {
         int i1 = str.indexOf(".");
         if (i1 != -1) {
            String s2 = str.substring(0, i1);
            s1 = s2;
         }
      }

      for (int i = 0; i < len; i++) {
         int i1 = s1.indexOf(".");
         if (i1 != -1) {
            String s2 = s1.substring(i1 + 1);
            s1 = s2;
         } else {
            s1 = "0";
         }
      }

      return s1;
   }

   private String[] getVersionPresentArray(String str, String[] list, int place) {
      String[] alist = new String[0];

      for (int i = 0; i < list.length; i++) {
         String s1 = list[i];
         String s3 = this.getString(s1, place);
         int ii = s3.indexOf(".");
         if (ii != -1) {
            s3 = s3.substring(0, ii);
         }

         if (s3.equals(str)) {
            int len = alist.length;
            String[] tmp = new String[len + 1];
            System.arraycopy(alist, 0, tmp, 0, len);
            tmp[len] = s1;
            alist = tmp;
         }
      }

      return alist;
   }

   public int checkGreater(String version1, String version2) {
      StringTokenizer stoken = new StringTokenizer(version1, ".");
      int tokencount = stoken.countTokens();

      for (int i = 0; i < tokencount; i++) {
         String tokenString = stoken.nextToken();
         String sec = this.getString(version2, i);
         if (sec.indexOf(".") != -1) {
            sec = sec.substring(0, sec.indexOf("."));
         }

         int fir = 0;
         int secon = 0;
         if (tokenString != null) {
            fir = Integer.parseInt(tokenString);
         }

         if (sec != null) {
            secon = Integer.parseInt(sec);
         }

         if (fir > secon) {
            return 0;
         }

         if (fir < secon) {
            return 1;
         }
      }

      StringTokenizer ss = new StringTokenizer(version2, ".");
      int count = ss.countTokens();
      return tokencount > count ? 0 : 1;
   }
}
