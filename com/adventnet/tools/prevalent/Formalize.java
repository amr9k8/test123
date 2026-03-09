package com.adventnet.tools.prevalent;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.StringTokenizer;

public final class Formalize {
   private static Formalize formalize = null;
   private String invalidKeyMesg = ToolsUtils.getString("Invalid") + " " + ToolsUtils.getString("License key");
   private String contactMesg = "Please contact\n\nAdventNet, Inc. \n5645 Gibraltar Drive\nPleasanton, CA 94588 USA\nPhone: +1-925-924-9500\nFax : +1-925-924-9600\nEmail : info@adventnet.com\nWebSite : http://www.adventnet.com";
   private int lType = 0;
   private int type = 0;
   private String productName = null;
   private String productVersion = null;

   private Formalize() {
   }

   public static Formalize getInstance() {
      if (formalize == null) {
         formalize = new Formalize();
      }

      return formalize;
   }

   public boolean doFormalize(String user, String company, String email, String userType, String key, boolean display) {
      NVariegation validation = NVariegation.getInstance();
      ArrayList s = null;
      String product = null;
      String productVersion = null;
      StringBuffer buffer = new StringBuffer();
      StringTokenizer st = new StringTokenizer(key, "-");

      while (st.hasMoreTokens()) {
         buffer.append(st.nextToken());
      }

      String trunKey = buffer.toString();

      try {
         Indication indicate = Indication.getInstance();
         indicate.deSerialize();
         int map = indicate.getProductName();
         indicate.productNameDeSerialize();
         int prod = indicate.getProductNameInt();
         if (map != prod) {
            LUtil.showError("ERROR CODE : 212", this.invalidKeyMesg, this.contactMesg, "Error", 212);
            return false;
         }

         this.setProductName(Laterality.productName[map]);
         product = String.valueOf(map);
         productVersion = indicate.getProductVersion();
         this.setProductVersion(productVersion);
         s = validation.getTrial(product, productVersion, user, company, trunKey, userType);
      } catch (Exception var32) {
         if (display) {
            LUtil.showError("ERROR CODE : 213", this.invalidKeyMesg, this.contactMesg, "Error", 213);
         } else {
            System.out.println("ERROR CODE : 213\n" + this.invalidKeyMesg + this.contactMesg);
         }

         return false;
      }

      if (s != null && s.contains(trunKey)) {
         this.lType = s.indexOf(trunKey) / 3;
         ROperation operation = ROperation.getInstance();
         String regisKey = operation.getRegValues(product, productVersion);
         int index = regisKey.lastIndexOf("-");
         String registryKey;
         if (index != -1) {
            registryKey = regisKey.substring(0, index);
         } else {
            registryKey = regisKey;
         }

         Clientele client = Clientele.getInstance();
         boolean registryboolean = false;
         if (userType.equals("T")) {
            Calendar cal = Calendar.getInstance();
            Date currentDate = Clientele.getCurrentDate(cal);
            String registryDate = "";
            if (index != -1) {
               registryDate = regisKey.substring(index + 1);
            }

            Date regTmpDate = null;
            if (!registryDate.equals("")) {
               regTmpDate = client.getTheDate(registryDate, true);
            }

            int check = -1;
            if (regTmpDate != null) {
               check = client.compareTo(regTmpDate, currentDate);
            }

            if (registryKey.equals(trunKey) && check > 0) {
               if (display) {
                  LUtil.showError("ERROR CODE : 207", this.invalidKeyMesg, this.contactMesg, "Error", 207);
               } else {
                  System.out.println("ERROR CODE : 207\n" + this.invalidKeyMesg + this.contactMesg);
               }

               return false;
            } else {
               String dd = validation.getTheValidKey();
               boolean cust = client.first(dd, user, company, trunKey);
               if (cust) {
                  String lastAccessDate = client.getTheLastAccessedDate();
                  String lastDate = "-" + lastAccessDate.replace(' ', ':');
                  registryboolean = operation.writeRegValue(product, productVersion, trunKey + lastDate);
                  if (display) {
                     String ls = "The evaluation period of this product ends on " + client.getEvaluationExpiryDate().toString();
                     LUtil.showError("", ls, this.contactMesg, "Information", -3);
                  } else {
                     System.out.println("\nThe evaluation period of this product ends on " + client.getEvaluationExpiryDate().toString() + "\n");
                     System.out.println("Press Enter to continue...");

                     try {
                        System.in.read();
                     } catch (Exception var30) {
                     }
                  }

                  return true;
               } else {
                  System.exit(0);
                  return false;
               }
            }
         } else {
            return client.getRegisterState(user, company, trunKey);
         }
      } else if (trunKey.length() == 20 && userType.equals("R")) {
         try {
            NRearward nRear = new NRearward(user, trunKey, Integer.parseInt(product));
            nRear.getRegistered();
            String[] props = nRear.getPropValues();
            this.lType = Integer.parseInt(props[3]);
            this.setOldType(this.lType);
            if (nRear.isValidationOk()) {
               return true;
            } else {
               if (display) {
                  LUtil.showError("ERROR CODE : 211", this.invalidKeyMesg, this.contactMesg, "Error", 211);
               } else {
                  System.out.println("ERROR CODE : 211\n" + this.invalidKeyMesg + this.contactMesg);
               }

               return false;
            }
         } catch (Exception var31) {
            if (display) {
               LUtil.showError("ERROR CODE : 210", this.invalidKeyMesg, this.contactMesg, "Error", 210);
            } else {
               System.out.println("ERROR CODE : 210\n" + this.invalidKeyMesg + this.contactMesg);
            }

            return false;
         }
      } else {
         if (display) {
            LUtil.showError("ERROR CODE : 209", this.invalidKeyMesg, this.contactMesg, "Error", 209);
         } else {
            System.out.println("ERROR CODE : 209\n" + this.invalidKeyMesg + this.contactMesg);
         }

         return false;
      }
   }

   private void setProductName(String name) {
      this.productName = name;
   }

   private void setProductVersion(String version) {
      this.productVersion = version;
   }

   public String getProductName() {
      return this.productName;
   }

   public String getProductVersion() {
      return this.productVersion;
   }

   public int getOldLType() {
      return this.lType;
   }

   public void setOldType(int ltype) {
      this.lType = ltype;
   }

   public int getType(String key) {
      this.setType(key);
      return this.type;
   }

   public int getType() {
      return this.type;
   }

   public void setType(String key) {
      try {
         Modulation k = Modulation.getInstance();
         WebGet wget = WebGet.getInstance();
         String str = wget.getValues(key, "WEB");
         StringTokenizer st = new StringTokenizer(str, ",");

         while (st.hasMoreTokens()) {
            String d = st.nextToken();
            String a = st.nextToken();
            if (a.length() == 3) {
               this.type = Integer.parseInt(a.substring(1, 2));
            }
         }
      } catch (Exception var8) {
      }
   }
}
