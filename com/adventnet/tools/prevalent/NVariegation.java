package com.adventnet.tools.prevalent;

import java.util.ArrayList;
import java.util.StringTokenizer;

public final class NVariegation {
   private static NVariegation varie = null;
   private String date = null;
   private String[] trialArray = new String[]{
      "a[dqQRCb", "afc@[rR[", "a[dqQRGq", "caa6VZN4", "a[dqQQNd", "a[dqQJSw", "aacQJRDc", "afc@[q]r", "aaa7@AQZ", "aadEXLmk"
   };
   private String invalidKeyMesg = ToolsUtils.getString("Invalid") + " " + ToolsUtils.getString("License key");
   private String contactMesg = "Please contact\n\nAdventNet, Inc. \n5645 Gibraltar Drive\nPleasanton, CA 94588 USA\nPhone: +1-925-924-9500\nFax : +1-925-924-9600\nEmail : info@adventnet.com\nWebSite : http://www.adventnet.com";

   private NVariegation() throws Exception {
   }

   public static NVariegation getInstance() {
      if (varie == null) {
         try {
            varie = new NVariegation();
         } catch (Exception var1) {
            var1.getMessage();
         }
      }

      return varie;
   }

   public String getTheMacID() throws Exception {
      Indication indi = Indication.getInstance();
      Intonation intonate = Intonation.getInstance();
      return intonate.getTheMAC(indi.getTheKey());
   }

   public ArrayList getTrial(String product, String version, String user, String company, String key, String userType) throws Exception {
      Modulation k = Modulation.getInstance();
      ArrayList list = new ArrayList();
      WebGet wget = WebGet.getInstance();
      String str = wget.getValues(key, "WEB");
      StringTokenizer st = new StringTokenizer(str, ",");
      String type = null;
      String d = null;

      String a;
      for (a = null; st.hasMoreTokens(); a = st.nextToken()) {
         d = st.nextToken();
      }

      if (a != null && a.length() == 3) {
         type = a.substring(1, 2);
      }

      if (userType.equals("T")) {
         if (d.length() == 3) {
            StringBuffer strBuff = new StringBuffer();
            strBuff.append(new Integer(k.getInt(d.charAt(0))).toString());
            strBuff.append(" ");
            strBuff.append(new Integer(k.getInt(d.charAt(1))).toString());
            strBuff.append(" ");
            strBuff.append(new Integer(k.getInt(d.charAt(2))).toString());
            this.date = strBuff.toString();
         }

         list.add(k.getKey(user, company, product, type, version, this.date, userType, "@@"));
      } else if (userType.equals("R") && key.length() == 24) {
         String macAdd = this.getTheMacID();
         if (!macAdd.equals("NULL") || !macAdd.equals("null")) {
            MacComp comp = MacComp.getInstance();
            String mac = MacComp.processString(comp.getTheStringForProcess(comp.getTheFinalValue(macAdd)));
            list.add(k.getKey(user, company, product, type, version, mac));
         }

         String[] macArray = new String[]{"db", "14", "e9", "41", "aa", "6b", "6c", "3c", "cd", "e3"};

         for (int i = 0; i < macArray.length; i++) {
            list.add(k.getKey(user, company, product, type, version, macArray[i]));
         }
      }

      return list;
   }

   public String getTheValidKey() {
      return this.date;
   }

   public boolean readFile() {
      Indication util = null;

      try {
         util = Indication.getInstance();
         util.deSerialize();
         util.productNameDeSerialize();
      } catch (Exception var20) {
         LUtil.showError("ERROR CODE : 210", this.invalidKeyMesg, this.contactMesg, "Error", 210);
         return false;
      }

      int map = util.getProductName();
      String product = new Integer(map).toString();
      int prod = util.getProductNameInt();
      if (map != prod) {
         LUtil.showError("ERROR CODE : 210", this.invalidKeyMesg, this.contactMesg, "Error", 210);
         return false;
      } else {
         String version = util.getProductVersion();
         String userName = util.getTheUserName();
         String companyName = util.getTheCompanyName();
         String key = util.getTheKey();
         String hostName = util.getTheHostName();
         String lastAccessedString = util.getLastAccessedDate();
         String regCheck = util.getTheRegCheck();

         try {
            try {
               ArrayList s = this.getTrial(product, version, userName, companyName, key, regCheck);
               if (s.contains(key)) {
                  ROperation operation = ROperation.getInstance();
                  String regisKey = operation.getRegValues(product, version);
                  int index = regisKey.lastIndexOf("-");
                  if (index != -1) {
                     String registryKey = regisKey.substring(0, index);
                  }

                  String dateKey = "";
                  if (regCheck.equals("T")) {
                     dateKey = "-" + lastAccessedString.replace(' ', ':');
                     boolean registryboolean = false;
                     registryboolean = operation.writeRegValue(product, version, key + dateKey);
                  }

                  if (key.length() == 24) {
                     Formalize.getInstance().setType(key);
                  }

                  return true;
               }

               if (key.length() == 20) {
                  try {
                     NRearward nRear = new NRearward(userName, key, map);
                     nRear.getRegistered();
                     String[] props = nRear.getPropValues();
                     int lType = Integer.parseInt(props[3]);
                     Formalize.getInstance().setOldType(lType);
                     return nRear.isValidationOk();
                  } catch (Exception var19) {
                     LUtil.showError("ERROR CODE : 210", this.invalidKeyMesg, this.contactMesg, "Error", 210);
                     return false;
                  }
               }

               return false;
            } catch (Exception var21) {
            }
         } catch (Exception var22) {
         }

         return false;
      }
   }

   public String getGeneratedValue(int index) {
      return this.trialArray[index];
   }
}
