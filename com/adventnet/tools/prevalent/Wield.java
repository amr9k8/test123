package com.adventnet.tools.prevalent;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.logging.Logger;
import javax.swing.LookAndFeel;

public final class Wield {
   private static final Logger LOGGER = Logger.getLogger(Wield.class.getName());
   private static Wield bare = null;
   private String title = null;
   private boolean displayFlag = false;
   private String dir = System.getProperty("user.dir");
   private final int NEWLICENSE = 0;
   private final int SP7LICENSE = 1;
   private final int OLDLICENSE = 2;
   private final int RUNTIME_LICENSE = 3;
   private int LICENSETYPE = -1;
   private String licenseFileDir = "classes";
   public final int STANDARD = 0;
   public final int PROFESSIONAL = 1;
   public final int OEM = 0;
   public final int ENTERPRISE = 1;
   public final int SERVICE_PROVIDER = 2;
   private Object lkey = null;
   private NThreadBare ntb = null;
   private ThreadWorn ntw = null;
   private RTObject rtObject = null;
   private static final String licenseBackUpDir = "keybkp";
   private static int restorationCount = 0;

   private Wield() {
   }

   public static Wield getInstance() {
      if (bare == null) {
         bare = new Wield();
      }

      return bare;
   }

   public void validateInvoke(String title) {
      this.validateInvoke(title, this.dir, true, this.licenseFileDir, false, null, null);
   }

   public void validateInvoke(String title, String dir) {
      this.validateInvoke(title, dir, true, this.licenseFileDir, false, null, null);
   }

   public void validateInvoke(String title, boolean displayFlag) {
      this.validateInvoke(title, null, displayFlag, this.licenseFileDir, false, null, null);
   }

   public void validateInvoke(String title, String dirArg, boolean displayFlag) {
      this.validateInvoke(title, dirArg, displayFlag, this.licenseFileDir, false, null, null);
   }

   public void validateInvoke(String title, String dirArg, boolean displayFlag, String licenseFilePath) {
      this.validateInvoke(title, dirArg, displayFlag, licenseFilePath, false, null, null);
   }

   public void validateInvoke(String title, String dirArg, boolean displayFlag, String licenseFilePath, boolean hideAgreement) {
      this.validateInvoke(title, dirArg, displayFlag, licenseFilePath, hideAgreement, null, null);
   }

   public void validateInvoke(String title, String dirArg, boolean displayFlag, String licenseFilePath, boolean hideAgreement, String licFile, String userName) {
      try {
         this.title = title;
         this.licenseFileDir = licenseFilePath;
         LUtil.setLicenseDir(this.licenseFileDir);
         if (dirArg != null && !dirArg.equals(".")) {
            this.dir = dirArg;
         }

         if (!this.dir.endsWith(File.separator)) {
            this.dir = this.dir + File.separator;
         }

         LUtil.setDir(this.dir);
         Indication.setDir(this.dir);
         this.displayFlag = displayFlag;
         if (this.checkForRuntime(displayFlag)) {
            return;
         }

         boolean reg = Boolean.valueOf(System.getProperty("Upgrade"));
         StringBuffer strBuff = new StringBuffer();
         strBuff.append("RE");
         strBuff.append("GK");
         strBuff.append("EY");
         strBuff.append("_DA");
         strBuff.append("TA");
         File regFile = this.getTheFile(strBuff.toString());
         if (regFile != null && regFile.exists() && !reg) {
            this.LICENSETYPE = 2;
            this.invokeOldLicense(title, this.dir, displayFlag);
            return;
         }

         StringBuffer strBuff1 = new StringBuffer();
         strBuff1.append("pet");
         strBuff1.append("info");
         strBuff1.append(".dat");
         StringBuffer strBuff2 = new StringBuffer();
         strBuff2.append("Adv");
         strBuff2.append("ent");
         strBuff2.append("Net");
         strBuff2.append("Li");
         strBuff2.append("cens");
         strBuff2.append("e.");
         strBuff2.append("a");
         strBuff2.append("li");
         File petFile = this.getTheFile(strBuff1.toString());
         File aliFile = this.getTheFile(strBuff2.toString());
         if (petFile != null && petFile.exists() && !reg) {
            File xFile = this.getXFile(this.dir, "AdventNetLicense.xml");
            if (!this.convertOldFile(displayFlag)) {
               return;
            }

            if (xFile.exists()) {
               this.LICENSETYPE = 0;
               this.invokeNewLicense(title, this.dir, displayFlag, hideAgreement, licFile, userName);
            } else {
               Indication indicate = null;
               boolean isPetinfoUsed = false;
               String regCheck = null;

               try {
                  indicate = Indication.getInstance();
                  indicate.deSerialize();
                  isPetinfoUsed = indicate.getFirstTimeUser();
                  regCheck = indicate.getTheRegCheck();
               } catch (Exception var25) {
                  this.showError("ERROR CODE : 536", "Invalid License File", displayFlag, 536);
                  return;
               }

               if (!isPetinfoUsed && !regCheck.equals("R")) {
                  if (aliFile != null && aliFile.exists() && !reg) {
                     this.aliFileCheck(aliFile, title, this.dir, displayFlag);
                  } else {
                     this.LICENSETYPE = 0;
                     this.invokeNewLicense(title, this.dir, displayFlag, hideAgreement, licFile, userName);
                  }
               } else if (regCheck.equals("T")) {
                  int noOfEvalDays = indicate.getNoOfEvalDays();
                  Calendar cal = new GregorianCalendar();
                  Date currDate = cal.getTime();
                  String evalExpiryString = indicate.getEvalExpiryDate();
                  Date evalExpiryDate = LUtil.getTheDate(evalExpiryString, false);
                  int i = currDate.compareTo(evalExpiryDate);
                  if (i > 0 && noOfEvalDays != 0) {
                     this.LICENSETYPE = 0;
                     this.invokeNewFreshLicense(title, this.dir, displayFlag);
                  } else {
                     this.LICENSETYPE = 1;
                     this.invokeSP7License(title, this.dir, displayFlag);
                  }
               } else if (regCheck.equals("R")) {
                  this.LICENSETYPE = 1;
                  this.invokeSP7License(title, this.dir, displayFlag);
               }
            }
         } else if (aliFile != null && aliFile.exists() && !reg) {
            this.aliFileCheck(aliFile, title, this.dir, displayFlag);
         } else {
            if (!this.convertOldFile(displayFlag)) {
               return;
            }

            this.LICENSETYPE = 0;
            this.invokeNewLicense(title, this.dir, displayFlag, hideAgreement, licFile, userName);
         }
      } catch (UnsupportedOperationException var26) {
         this.validateInvoke(title, dirArg, false, licenseFilePath, hideAgreement, licFile, userName);
      }
   }

   private Object methodInvoke(Method meth, Object obj, Object[] array) {
      Object uri = null;

      try {
         uri = meth.invoke(obj, array);
      } catch (InvocationTargetException var6) {
      } catch (IllegalAccessException var7) {
      }

      return uri;
   }

   private void aliFileCheck(File aliFile, String title, String dir, boolean displayFlag) {
      Object info = null;

      try {
         info = this.getLicenseInfo();
         Method method = this.getMethod(info.getClass(), "deSerialize", null);
         this.methodInvoke(method, info, null);
      } catch (Exception var26) {
         this.showError("ERROR CODE : 528", "Invalid License File", displayFlag, 528);
         return;
      }

      Method method = this.getMethod(info.getClass(), "getFirstTimeUser", null);
      Boolean bool = (Boolean)this.methodInvoke(method, info, null);
      boolean alreadyTrialUser = bool;
      Method method1 = this.getMethod(info.getClass(), "getNoOfEvalDays", null);
      Integer daysLeft = (Integer)this.methodInvoke(method1, info, null);
      int nodaysLeft = daysLeft;
      Calendar cal = new GregorianCalendar();
      Date currDate = cal.getTime();
      Method method2 = this.getMethod(info.getClass(), "getEvalExpiryDate", null);
      Date evalExpiryDate = (Date)this.methodInvoke(method2, info, null);
      int i = currDate.compareTo(evalExpiryDate);
      if (!alreadyTrialUser || i > 0 && nodaysLeft != 0) {
         Indication indicate = null;

         try {
            indicate = Indication.getInstance();
            indicate.deSerialize();
         } catch (Exception var25) {
            this.showError("ERROR CODE : 529", "Invalid License File", displayFlag, 529);
            return;
         }

         if (alreadyTrialUser && indicate.getTheRegCheck().equals("T") && !indicate.getFirstTimeUser()) {
            Class a = this.getForNamedClass("com.adventnet.tools.license.CustomerLicense");
            Constructor cons = null;
            Object uri = null;

            try {
               cons = a.getConstructor(null);
            } catch (NoSuchMethodException var24) {
               var24.printStackTrace();
            }

            uri = this.getObject(cons, null);
            Class[] array = new Class[]{String.class};
            Method lSMethod = this.getMethod(uri.getClass(), "getCustomerLicenseState", array);
            Object[] args = new Object[]{dir};
            this.methodInvoke(lSMethod, uri, args);
         }

         this.LICENSETYPE = 0;
         this.invokeNewLicense(title, dir, displayFlag, false, null, null);
      } else {
         this.LICENSETYPE = 2;
         this.invokeOldLicense(title, dir, displayFlag);
      }
   }

   private void invokeOldLicense(String title, String dir, boolean displayFlag) {
      try {
         Object info = null;

         try {
            info = this.getLicenseInfo();
            Method method = this.getMethod(info.getClass(), "deSerialize", null);
            this.methodInvoke(method, info, null);
         } catch (Exception var16) {
            this.showError("ERROR CODE : 475", "Invalid License File", displayFlag, 475);
            return;
         }

         Method method = this.getMethod(info.getClass(), "getConfigRegUser", null);
         Boolean bool = (Boolean)this.methodInvoke(method, info, null);
         boolean configRegUser = bool;
         Method method1 = this.getMethod(info.getClass(), "getNoOfEvalDays", null);
         Integer daysLeft = (Integer)this.methodInvoke(method1, info, null);
         int nodaysLeft = daysLeft;
         Calendar cal = new GregorianCalendar();
         Date currDate = cal.getTime();
         Method method2 = this.getMethod(info.getClass(), "getRegistrationExpiryDate", null);
         Date evalExpiryDate = (Date)this.methodInvoke(method2, info, null);
         int i = currDate.compareTo(evalExpiryDate);
         if (!configRegUser && (i > 0 || nodaysLeft == 0)) {
            if (!this.convertOldFile(displayFlag)) {
               return;
            }

            this.LICENSETYPE = 0;
            this.invokeNewLicense(title, dir, displayFlag, false, null, null);
         } else {
            this.lkey = this.getLicensingKey();
         }
      } catch (Exception var17) {
      }
   }

   private Method getMethod(Class obj, String name, Class[] arg) {
      Method method = null;

      try {
         return obj.getMethod(name, arg);
      } catch (NoSuchMethodException var6) {
         var6.printStackTrace();
         return method;
      }
   }

   private Object getLicensingKey() {
      try {
         Class a = this.getForNamedClass("com.adventnet.tools.license.LicensingKey");
         Class[] classArray = new Class[]{Class.forName("java.lang.String"), Class.forName("java.lang.String"), boolean.class};
         Constructor cons = null;
         Object uri = null;

         try {
            cons = a.getConstructor(classArray);
         } catch (NoSuchMethodException var7) {
            var7.printStackTrace();
         }

         Boolean boolValue = new Boolean(String.valueOf(this.displayFlag));
         Object[] args = new Object[]{this.title, this.dir, boolValue};
         return this.getObject(cons, args);
      } catch (Exception var8) {
         return null;
      }
   }

   private Object getObject(Constructor cons, Object[] args) {
      Object uri = null;

      try {
         uri = cons.newInstance(args);
      } catch (InvocationTargetException var5) {
         var5.printStackTrace();
      } catch (IllegalAccessException var6) {
         var6.printStackTrace();
      } catch (InstantiationException var7) {
         var7.printStackTrace();
      }

      return uri;
   }

   private Class getForNamedClass(String className) {
      Class forNamedClass = null;

      try {
         forNamedClass = Class.forName(className);
      } catch (ClassNotFoundException var4) {
         var4.printStackTrace();
      }

      return forNamedClass;
   }

   private Object getLicenseInfo() {
      try {
         StringBuffer strBuff2 = new StringBuffer();
         strBuff2.append("Adv");
         strBuff2.append("ent");
         strBuff2.append("Net");
         strBuff2.append("Li");
         strBuff2.append("cens");
         strBuff2.append("e.");
         strBuff2.append("a");
         strBuff2.append("li");
         File aliFile = this.getTheFile(strBuff2.toString());
         Class a = this.getForNamedClass("com.adventnet.tools.license.LicenseInfo");
         Class[] classArray = new Class[]{File.class};
         Constructor cons = null;
         Object uri = null;

         try {
            cons = a.getConstructor(classArray);
         } catch (NoSuchMethodException var8) {
            var8.printStackTrace();
         }

         Object[] args = new Object[]{aliFile};
         return this.getObject(cons, args);
      } catch (Exception var9) {
         return null;
      }
   }

   private void invokeSP7License(String title, String dir, boolean displayFlag) {
      this.ntb = new NThreadBare();
      if (dir != null) {
         try {
            Indication.setDir(dir);
         } catch (Exception var5) {
            this.showError("ERROR CODE : 530", "Invalid License File", displayFlag, 530);
            return;
         }

         Clientele.getInstance().setDir(dir);
      }

      this.ntb.initalize(title, dir, displayFlag);
   }

   private void invokeNewFreshLicense(String title, String dir, boolean displayFlag) {
      this.ntw = new ThreadWorn();
      if (dir != null) {
         try {
            LUtil.setDir(dir);
            Indication.setDir(dir);
         } catch (Exception var5) {
            this.showError("ERROR CODE : 470", "Invalid License File", displayFlag, 470);
            return;
         }
      }

      this.ntw.initalizeForLauncher(title, dir, displayFlag);
      this.ntw.showLicenseScreen();
   }

   private void invokeNewLicense(String title, String dir, boolean displayFlag, boolean hideAgreement, String licFile, String userName) {
      this.ntw = new ThreadWorn();
      if (dir != null) {
         try {
            LUtil.setDir(dir);
            Indication.setDir(dir);
            this.ntw.initalize(title, dir, displayFlag, hideAgreement, licFile, userName);
         } catch (Exception var8) {
            this.showError("ERROR CODE : 531", "Invalid License File", displayFlag, 531);
            return;
         }
      }
   }

   public long getEvaluationDays() {
      if (this.LICENSETYPE == 2) {
         try {
            StringBuffer strBuff = new StringBuffer();
            strBuff.append("RE");
            strBuff.append("GK");
            strBuff.append("EY");
            strBuff.append("_DA");
            strBuff.append("TA");
            File regFile = this.getTheFile(strBuff.toString());
            if (regFile != null && regFile.exists()) {
               return 0L;
            } else {
               Method method = this.getMethod(this.lkey.getClass(), "getDays", null);
               Long longValue = (Long)this.methodInvoke(method, this.lkey, null);
               return longValue;
            }
         } catch (Exception var5) {
            return 0L;
         }
      } else if (this.LICENSETYPE == 1) {
         String check = null;

         try {
            Indication indication = Indication.getInstance();
            indication.deSerialize();
            check = indication.getTheRegCheck();
         } catch (Exception var6) {
            return 0L;
         }

         return check.equals("T") ? this.ntb.getEvaluationDays() : 0L;
      } else if (this.LICENSETYPE == 0) {
         return this.ntw.getEvaluationDays();
      } else {
         return this.LICENSETYPE == 3 ? 0L : 0L;
      }
   }

   public String getUserName() {
      if (this.LICENSETYPE == 2) {
         Method method = this.getMethod(this.lkey.getClass(), "getLicenseDetails", null);
         Method keyDetailsMethod = null;
         Object uri = null;
         uri = this.methodInvoke(method, this.lkey, null);
         keyDetailsMethod = this.getMethod(uri.getClass(), "getUserName", null);
         return (String)this.methodInvoke(keyDetailsMethod, uri, null);
      } else if (this.LICENSETYPE == 1) {
         try {
            Indication indication = Indication.getInstance();
            indication.deSerialize();
            return indication.getTheUserName();
         } catch (Exception var4) {
            return null;
         }
      } else if (this.LICENSETYPE == 0) {
         return this.ntw.getUserName();
      } else {
         return this.LICENSETYPE == 3 ? null : null;
      }
   }

   public String getCompanyName() {
      if (this.LICENSETYPE == 2) {
         Method method = this.getMethod(this.lkey.getClass(), "getLicenseDetails", null);
         Object uri = null;
         Constructor cons = null;
         Method keyDetailsMethod = null;
         uri = this.methodInvoke(method, this.lkey, null);
         keyDetailsMethod = this.getMethod(uri.getClass(), "getCompanyName", null);
         return (String)this.methodInvoke(keyDetailsMethod, uri, null);
      } else if (this.LICENSETYPE == 1) {
         try {
            Indication indication = Indication.getInstance();
            indication.deSerialize();
            return indication.getTheCompanyName();
         } catch (Exception var5) {
            return null;
         }
      } else if (this.LICENSETYPE == 0) {
         return this.ntw.getCompanyName();
      } else {
         return this.LICENSETYPE == 3 ? null : null;
      }
   }

   public String getProductName() {
      if (this.LICENSETYPE == 2) {
         try {
            Object linfo = this.getLicenseInfo();
            Method method = this.getMethod(linfo.getClass(), "deSerialize", null);
            this.methodInvoke(method, linfo, null);
            Method method1 = this.getMethod(linfo.getClass(), "getProductName", null);
            Integer prod = (Integer)method1.invoke(linfo, null);
            int prd = prod;
            Class a = this.getForNamedClass("com.adventnet.tools.license.LicenseMap");
            Field field = a.getField("productName");
            String[] lSMethod = (String[])field.get(a);
            return lSMethod[prd];
         } catch (Exception var9) {
            return null;
         }
      } else if (this.LICENSETYPE == 1) {
         try {
            Indication util = Indication.getInstance();
            util.deSerialize();
            return Laterality.productName[util.getProductName()];
         } catch (Exception var10) {
            return null;
         }
      } else if (this.LICENSETYPE == 0) {
         return this.ntw.getProductName();
      } else if (this.LICENSETYPE == 3) {
         return this.rtObject != null ? this.rtObject.getProductName() : null;
      } else {
         return null;
      }
   }

   public String getProductVersion() {
      if (this.LICENSETYPE == 2) {
         try {
            Object linfo = this.getLicenseInfo();
            Method method = this.getMethod(linfo.getClass(), "deSerialize", null);
            this.methodInvoke(method, linfo, null);
            Method method1 = this.getMethod(linfo.getClass(), "getProductVersion", null);
            Float bool = (Float)this.methodInvoke(method1, linfo, null);
            return String.valueOf(bool.floatValue());
         } catch (Exception var5) {
            return null;
         }
      } else if (this.LICENSETYPE == 1) {
         try {
            Indication util = Indication.getInstance();
            util.deSerialize();
            return util.getProductVersion();
         } catch (Exception var6) {
            return null;
         }
      } else if (this.LICENSETYPE == 0) {
         return this.ntw.getProductVersion();
      } else if (this.LICENSETYPE == 3) {
         return this.rtObject != null ? this.rtObject.getProductVersion() : null;
      } else {
         return null;
      }
   }

   public int getLicenseType() {
      if (this.LICENSETYPE == 2) {
         String strType = this.getOldType();
         if (strType == null) {
            return -1;
         } else if (strType.equals("Trial User")) {
            String type = LUtil.getMapping(2);
            String version = this.getProductVersion();
            return this.getOldTypeInt(version, type);
         } else {
            int oldType = Integer.parseInt(strType);
            String type = LUtil.getMapping(oldType);
            String version = this.getProductVersion();
            return this.getOldTypeInt(version, type);
         }
      } else if (this.LICENSETYPE == 1) {
         if (this.ntb != null) {
            int spType = this.ntb.getType();
            String type = LUtil.getMapping(spType);
            String version = this.getProductVersion();
            Product suppProd = this.getSupportedProduct(version, type);
            if (suppProd == null) {
               return -1;
            } else {
               String stype = new String(Encode.revShiftBytes(suppProd.getProductLicenseType()));
               return LUtil.getNewType(stype);
            }
         } else {
            return -1;
         }
      } else if (this.LICENSETYPE == 0) {
         return this.ntw != null ? this.ntw.getType() : -1;
      } else if (this.LICENSETYPE == 3) {
         return this.rtObject != null ? this.rtObject.getType() : -1;
      } else {
         return -1;
      }
   }

   private int getOldTypeInt(String version, String type) {
      Product suppProd = this.getSupportedProduct(version, type);
      if (suppProd == null) {
         return -1;
      } else {
         String stype = new String(Encode.revShiftBytes(suppProd.getProductLicenseType()));
         return LUtil.getNewType(stype);
      }
   }

   public String getLicenseTypeString() {
      if (this.LICENSETYPE == 2) {
         String strType = this.getOldType();
         if (strType == null) {
            return null;
         } else if (strType.equals("Trial User")) {
            String type = LUtil.getMapping(2);
            String version = this.getProductVersion();
            return this.getOldTypeString(version, type);
         } else {
            int oldType = Integer.parseInt(strType);
            String type = LUtil.getMapping(oldType);
            String version = this.getProductVersion();
            return this.getOldTypeString(version, type);
         }
      } else if (this.LICENSETYPE == 1) {
         if (this.ntb != null) {
            int spType = this.ntb.getType();
            String type = LUtil.getMapping(spType);
            String version = this.getProductVersion();
            Product suppProd = this.getSupportedProduct(version, type);
            return suppProd == null ? null : new String(Encode.revShiftBytes(suppProd.getProductLicenseType()));
         } else {
            return null;
         }
      } else if (this.LICENSETYPE == 0) {
         return this.ntw != null ? this.ntw.getTypeString() : null;
      } else if (this.LICENSETYPE == 3) {
         return this.rtObject != null ? this.rtObject.getTypeString() : null;
      } else {
         return null;
      }
   }

   private String getOldTypeString(String version, String type) {
      Product suppProd = this.getSupportedProduct(version, type);
      return suppProd == null ? null : new String(Encode.revShiftBytes(suppProd.getProductLicenseType()));
   }

   public int getProductCategory() {
      if (this.LICENSETYPE == 2) {
         String strType = this.getOldType();
         if (strType == null) {
            return -1;
         } else if (strType.equals("Trial User")) {
            String type = LUtil.getMapping(2);
            String version = this.getProductVersion();
            return this.getOldProductCategoryInt(version, type);
         } else {
            int oldType = Integer.parseInt(strType);
            String type = LUtil.getMapping(oldType);
            String version = this.getProductVersion();
            return this.getOldProductCategoryInt(version, type);
         }
      } else if (this.LICENSETYPE == 1) {
         if (this.ntb != null) {
            int spType = this.ntb.getType();
            String type = LUtil.getMapping(spType);
            String version = this.getProductVersion();
            Product suppProd = this.getSupportedProduct(version, type);
            if (suppProd == null) {
               return -1;
            } else {
               String stype = new String(Encode.revShiftBytes(suppProd.getProductCategory()));
               return LUtil.getNewCategory(stype);
            }
         } else {
            return -1;
         }
      } else if (this.LICENSETYPE == 0) {
         return this.ntw != null ? this.ntw.getProductCategory() : -1;
      } else if (this.LICENSETYPE == 3) {
         return this.rtObject != null ? this.rtObject.getProductCategory() : -1;
      } else {
         return -1;
      }
   }

   private int getOldProductCategoryInt(String version, String type) {
      Product suppProd = this.getSupportedProduct(version, type);
      if (suppProd == null) {
         return -1;
      } else {
         String stype = new String(Encode.revShiftBytes(suppProd.getProductCategory()));
         return LUtil.getNewCategory(stype);
      }
   }

   public String getProductCategoryString() {
      if (this.LICENSETYPE == 2) {
         String strType = this.getOldType();
         if (strType == null) {
            return null;
         } else if (strType.equals("Trial User")) {
            String type = LUtil.getMapping(2);
            String version = this.getProductVersion();
            return this.getOldProductCategoryString(version, type);
         } else {
            int oldType = Integer.parseInt(strType);
            String type = LUtil.getMapping(oldType);
            String version = this.getProductVersion();
            return this.getOldProductCategoryString(version, type);
         }
      } else if (this.LICENSETYPE == 1) {
         if (this.ntb != null) {
            int spType = this.ntb.getType();
            String type = LUtil.getMapping(spType);
            String version = this.getProductVersion();
            Product suppProd = this.getSupportedProduct(version, type);
            return suppProd == null ? null : new String(Encode.revShiftBytes(suppProd.getProductCategory()));
         } else {
            return null;
         }
      } else if (this.LICENSETYPE == 0) {
         return this.ntw != null ? this.ntw.getProductCategoryString() : null;
      } else if (this.LICENSETYPE == 3) {
         return this.rtObject != null ? this.rtObject.getProductCategoryString() : null;
      } else {
         return null;
      }
   }

   private String getOldProductCategoryString(String version, String type) {
      Product suppProd = this.getSupportedProduct(version, type);
      return suppProd == null ? null : new String(Encode.revShiftBytes(suppProd.getProductCategory()));
   }

   private Product getSupportedProduct(String version, String type) {
      BObject bobject = null;

      try {
         Indication indication = Indication.getInstance();
         indication.productNameDeSerialize();
         bobject = indication.getBCObject();
         return bobject.getSupportedProduct(version, type);
      } catch (Exception var5) {
         var5.printStackTrace();
         return null;
      }
   }

   public boolean isModulePresent(String moduleName) {
      if (this.LICENSETYPE == 2) {
         String strType = this.getOldType();
         if (strType == null) {
            return false;
         } else if (strType.equals("Trial User")) {
            String version = this.getProductVersion();
            String type = LUtil.getMapping(2);
            return this.isOldModulePresent(version, type, moduleName);
         } else {
            int oldType = Integer.parseInt(strType);
            String type = LUtil.getMapping(oldType);
            String version = this.getProductVersion();
            return this.isOldModulePresent(version, type, moduleName);
         }
      } else if (this.LICENSETYPE == 1) {
         if (this.ntb != null) {
            int spType = this.ntb.getType();
            String type = LUtil.getMapping(spType);
            String version = this.getProductVersion();
            Product suppProd = this.getSupportedProduct(version, type);
            if (suppProd == null) {
               return false;
            } else {
               ArrayList components = suppProd.getComponents();
               if (components != null) {
                  int size = components.size();

                  for (int i = 0; i < size; i++) {
                     Component comp = (Component)components.get(i);
                     String name = comp.getName();
                     if (name.equals(Encode.swap(moduleName))) {
                        return true;
                     }
                  }

                  return false;
               } else {
                  return false;
               }
            }
         } else {
            return false;
         }
      } else if (this.LICENSETYPE == 0) {
         return this.ntw != null ? this.ntw.isModulePresent(moduleName) : false;
      } else if (this.LICENSETYPE == 3) {
         return this.rtObject != null ? this.rtObject.isModulePresent(moduleName) : false;
      } else {
         return false;
      }
   }

   private boolean isOldModulePresent(String version, String type, String moduleName) {
      Product suppProd = this.getSupportedProduct(version, type);
      if (suppProd == null) {
         return false;
      } else {
         ArrayList components = suppProd.getComponents();
         if (components != null) {
            int size = components.size();

            for (int i = 0; i < size; i++) {
               Component comp = (Component)components.get(i);
               String name = comp.getName();
               if (name.equals(Encode.swap(moduleName))) {
                  return true;
               }
            }

            return false;
         } else {
            return false;
         }
      }
   }

   public ArrayList getAllModules() {
      if (this.LICENSETYPE == 0) {
         return this.ntw != null ? this.ntw.getAllModules() : null;
      } else {
         return null;
      }
   }

   public String getAllModulesAsJson(boolean includeOnlyLicenseModules) {
      return this.ntw.getAllModulesAsJson(includeOnlyLicenseModules);
   }

   public String getUserInfoJson() {
      return this.ntw.getUserInfoJson();
   }

   public ArrayList<HashMap<String, Properties>> getAllModuleProperties(boolean includeOnlyLicenseModules) {
      return this.ntw.getAllModuleProperties(includeOnlyLicenseModules);
   }

   public Properties getModuleProperties(String moduleName) {
      if (this.LICENSETYPE == 2) {
         String strType = this.getOldType();
         if (strType == null) {
            return null;
         } else if (strType.equals("Trial User")) {
            String version = this.getProductVersion();
            String type = LUtil.getMapping(2);
            return this.getOldProperties(version, type, moduleName);
         } else {
            int oldType = Integer.parseInt(strType);
            String type = LUtil.getMapping(oldType);
            String version = this.getProductVersion();
            return this.getOldProperties(version, type, moduleName);
         }
      } else if (this.LICENSETYPE != 1) {
         if (this.LICENSETYPE == 0) {
            return this.ntw != null ? this.ntw.getModuleProperties(moduleName) : null;
         } else if (this.LICENSETYPE == 3) {
            return this.rtObject != null ? this.rtObject.getModuleProperties(moduleName) : null;
         } else {
            return null;
         }
      } else if (this.ntb == null) {
         return null;
      } else {
         int spType = this.ntb.getType();
         String type = LUtil.getMapping(spType);
         String version = this.getProductVersion();
         Product suppProd = this.getSupportedProduct(version, type);
         if (suppProd == null) {
            return null;
         } else {
            ArrayList components = suppProd.getComponents();
            if (components == null) {
               return null;
            } else {
               int size = components.size();

               for (int i = 0; i < size; i++) {
                  Component comp = (Component)components.get(i);
                  String name = comp.getName();
                  if (name.equals(Encode.swap(moduleName))) {
                     Properties prop = new Properties();
                     ArrayList list = comp.getProperties();
                     int count = list.size();

                     for (int j = 0; j < count; j += 2) {
                        Object key = list.get(j);
                        Object value = list.get(j + 1);
                        prop.put(key, value);
                     }

                     return prop;
                  }
               }

               return null;
            }
         }
      }
   }

   private Properties getOldProperties(String version, String type, String moduleName) {
      Product suppProd = this.getSupportedProduct(version, type);
      if (suppProd == null) {
         return null;
      } else {
         ArrayList components = suppProd.getComponents();
         if (components == null) {
            return null;
         } else {
            int size = components.size();

            for (int i = 0; i < size; i++) {
               Component comp = (Component)components.get(i);
               String name = comp.getName();
               if (name.equals(Encode.swap(moduleName))) {
                  Properties prop = new Properties();
                  ArrayList list = comp.getProperties();
                  int count = list.size();

                  for (int j = 0; j < count; j += 2) {
                     Object key = list.get(j);
                     Object value = list.get(j + 1);
                     prop.put(key, value);
                  }

                  return prop;
               }
            }

            return null;
         }
      }
   }

   public boolean isBare() {
      if (this.LICENSETYPE == 2) {
         Method method = this.getMethod(this.lkey.getClass(), "isValidationOk", null);
         Boolean bool = (Boolean)this.methodInvoke(method, this.lkey, null);
         return bool;
      } else if (this.LICENSETYPE == 1) {
         return this.ntb != null ? this.ntb.isBare() : false;
      } else if (this.LICENSETYPE == 0) {
         if (restorationCount == 0) {
            restorationCount++;
            RestoreBackUp rbackUp = new RestoreBackUp();
            rbackUp.licenseRestoreValidation(this.ntw, "keybkp", this.licenseFileDir, this.dir);
         }

         return this.ntw != null ? this.ntw.isBare() : false;
      } else if (this.LICENSETYPE == 3) {
         return this.rtObject != null ? this.rtObject.isBare() : false;
      } else {
         return false;
      }
   }

   private File getTheFile(String fileNameArg) {
      File lFile = new File(fileNameArg);
      if (!lFile.exists()) {
         lFile = new File(this.dir + File.separatorChar + fileNameArg);
         if (lFile.exists()) {
            return lFile;
         }

         lFile = new File(LUtil.getDir() + File.separator + LUtil.getLicenseDir() + File.separator + fileNameArg);
         if (lFile.exists()) {
            return lFile;
         }

         URL fileUrl = this.getClass().getResource("/" + fileNameArg);

         try {
            String fName = LUtil.getFileName(fileUrl);
            lFile = new File(fName);
         } catch (Exception var5) {
         }
      }

      return lFile;
   }

   public String getUserType() {
      if (this.LICENSETYPE == 2) {
         StringBuffer strBuff = new StringBuffer();
         strBuff.append("RE");
         strBuff.append("GK");
         strBuff.append("EY");
         strBuff.append("_DA");
         strBuff.append("TA");
         File regFile = this.getTheFile(strBuff.toString());
         return regFile != null && regFile.exists() ? "R" : "T";
      } else if (this.LICENSETYPE == 1) {
         String check = null;

         try {
            Indication indication = Indication.getInstance();
            indication.deSerialize();
            return indication.getTheRegCheck();
         } catch (Exception var3) {
            return null;
         }
      } else if (this.LICENSETYPE == 0) {
         return this.ntw.getUserType();
      } else if (this.LICENSETYPE == 3) {
         return this.rtObject != null ? this.rtObject.getUserType() : null;
      } else {
         return null;
      }
   }

   private void showError(String code, String invalidFile, boolean mode, int codeInt) {
      String contactMesg = "Please contact\n\nAdventNet, Inc. \n5645 Gibraltar Drive\nPleasanton, CA 94588 USA\nPhone: +1-925-924-9500\nFax : +1-925-924-9600\nEmail : info@adventnet.com\nWebSite : http://www.adventnet.com";
      if (mode) {
         LUtil.showError(code, invalidFile, contactMesg, "Error", codeInt);
      } else {
         LUtil.showCMDError(code, invalidFile, contactMesg, codeInt);
      }
   }

   private boolean convertOldFile(boolean displayFlag) {
      try {
         Indication indication = Indication.getInstance();
         indication.deSerialize();
         return true;
      } catch (FileNotFoundException var3) {
         this.showError("ERROR CODE : 1003", "File access denied, Check the user previllages , For more details", displayFlag, 1003);
         return false;
      } catch (IOException var4) {
         var4.printStackTrace();
         this.showError("ERROR CODE : 1010", "Invalid License File", displayFlag, 1010);
         return false;
      } catch (Exception var5) {
         var5.printStackTrace();
         this.showError("ERROR CODE : 535", "Invalid License File", displayFlag, 535);
         return false;
      }
   }

   private String getOldType() {
      Method keyDetailsMethod = null;
      Object uri = null;
      Method method = this.getMethod(this.lkey.getClass(), "getLicenseDetails", null);
      Class a = method.getReturnType();
      uri = this.methodInvoke(method, this.lkey, null);
      keyDetailsMethod = this.getMethod(uri.getClass(), "getTypeOfLicense", null);
      return (String)this.methodInvoke(keyDetailsMethod, uri, null);
   }

   private boolean checkForRuntime(boolean displayFlag) {
      String lFile = null;
      StringBuffer runFile = new StringBuffer();
      runFile.append("com/adv");
      runFile.append("entnet/tools");
      runFile.append("/prevalent/");
      runFile.append("Run");
      runFile.append("time");
      runFile.append(".xml");
      URL fileUrl = this.getClass().getResource("/" + runFile.toString());

      try {
         lFile = LUtil.getFileName(fileUrl);
      } catch (Exception var7) {
      }

      if (lFile == null) {
         return false;
      } else {
         try {
            this.LICENSETYPE = 3;
            this.rtObject = new RTObject(lFile, displayFlag);
            return true;
         } catch (Exception var6) {
            this.showError("ERROR CODE : 481", "Invalid License File", displayFlag, 481);
            return false;
         }
      }
   }

   public void showRegistrationScreen(LookAndFeel laf) {
      if (this.ntw == null) {
         this.ntw = new ThreadWorn();
         this.ntw.initalizeForLauncher(this.title, this.dir, this.displayFlag);
      }

      this.ntw.showRegistrationScreen(laf);
   }

   public boolean invokeRegistrationScreen(LookAndFeel laf) {
      if (this.ntw == null) {
         this.ntw = new ThreadWorn();
         this.ntw.initalizeForLauncher(this.title, this.dir, this.displayFlag);
      }

      return this.ntw.invokeRegistrationScreen(laf);
   }

   public String getEvaluationExpiryDate() {
      if (this.LICENSETYPE == 2) {
         return null;
      } else if (this.LICENSETYPE == 1) {
         try {
            Indication util = Indication.getInstance();
            util.deSerialize();
            return util.getEvalExpiryDate();
         } catch (Exception var2) {
            return null;
         }
      } else if (this.LICENSETYPE == 0) {
         return !this.ntw.getEvaluationExpiryDate().equals("never")
               && this.ntw.getEvaluationExpiryDate() != null
               && !this.ntw.getEvaluationExpiryDate().equals("null")
               && !this.ntw.getEvaluationExpiryDate().equals("")
            ? this.addOneMonth(this.ntw.getEvaluationExpiryDate())
            : this.ntw.getEvaluationExpiryDate();
      } else {
         return this.LICENSETYPE == 3 ? null : null;
      }
   }

   public void setLocale(String language, String country) {
      if (language != null && country != null) {
         ToolsUtils.setLocale(new Locale(language, country));
      }
   }

   public void setBundleName(String fileName) {
      if (fileName != null) {
         ToolsUtils.setBundleName(fileName);
      }
   }

   public void setSearchPath(String path) {
      if (path != null) {
         ToolsUtils.setSearchPath(path);
      }
   }

   private File getXFile(String homeDir, String fileName) {
      File lFile = new File(homeDir + File.separator + LUtil.getLicenseDir() + File.separator + fileName);
      if (!lFile.exists()) {
         URL fileUrl = this.getClass().getResource("/" + fileName);

         try {
            String fName = LUtil.getFileName(fileUrl);
            lFile = new File(fName);
         } catch (Exception var6) {
         }
      }

      return lFile;
   }

   public void reloadXmlFile() {
      this.ntw.reInitialize();
   }

   public int getRemainingDaysForModule(String addonmodule) {
      int remainingDays = -1;
      Wield licenseObj = getInstance();
      Properties addonLicenseProps = licenseObj.getModuleProperties(addonmodule);
      if (addonLicenseProps != null) {
         String expiryDateStr = addonLicenseProps.getProperty("Expiry");
         if (expiryDateStr == null) {
            return -2;
         }

         StringTokenizer dateToks = new StringTokenizer(expiryDateStr, "-");
         int year = Integer.parseInt(dateToks.nextToken());
         int month = Integer.parseInt(dateToks.nextToken()) - 1;
         int date = Integer.parseInt(dateToks.nextToken());
         Calendar cal = Calendar.getInstance();
         cal.set(year, month, date);
         Date expiryDate = cal.getTime();
         long expiryInMillis = expiryDate.getTime();
         long remainingDaysInMillis = expiryInMillis - System.currentTimeMillis() + 1L;
         remainingDays = (int)(remainingDaysInMillis / 86400000L);
         if (--remainingDays < 0) {
            remainingDays = -1;
         }
      }

      return remainingDays;
   }

   public String addOneMonth(String actDate) {
      ArrayList dateList = new ArrayList();
      StringTokenizer st = new StringTokenizer(actDate, " ");

      while (st.hasMoreTokens()) {
         dateList.add(st.nextElement());
      }

      int y = new Integer((String)dateList.get(0));
      int m = new Integer((String)dateList.get(1));
      int d = new Integer((String)dateList.get(2));
      return Integer.toString(y) + " " + Integer.toString(m + 1) + " " + Integer.toString(d);
   }

   public String getUserTypeString() {
      return this.ntw.getUserTypeString();
   }

   public String getAMSExpiry() {
      return this.ntw.getAMSExpiry();
   }

   public boolean doValidation(String existingLicenseDir, String userName, String newLicenseDir, boolean mode, boolean licenseBack) {
      Validation valid = Validation.getInstance();
      boolean validationResult = valid.doValidation(existingLicenseDir, userName, newLicenseDir, mode, true);
      if (validationResult && licenseBack) {
         this.copyLicenseFiles(existingLicenseDir, newLicenseDir);
      }

      return validationResult;
   }

   private void copyLicenseFiles(String homeDir, String newLicenseFile) {
      LOGGER.info("license back up started ");
      File backUpDir = new File(homeDir + File.separator + "keybkp");
      if (!backUpDir.exists()) {
         backUpDir.mkdirs();
      }

      RestoreBackUp rbackUp = new RestoreBackUp();

      try {
         rbackUp.copyFile(
            homeDir + File.separator + this.licenseFileDir + File.separator + "product.dat",
            homeDir + File.separator + "keybkp" + File.separator + "product.dat"
         );
         rbackUp.copyFile(
            homeDir + File.separator + this.licenseFileDir + File.separator + "petinfo.dat",
            homeDir + File.separator + "keybkp" + File.separator + "petinfo.dat"
         );
         rbackUp.copyFile(newLicenseFile, homeDir + File.separator + "keybkp" + File.separator + "AdventNetLicense.xml");
         System.out.println("license back up completed ..");
      } catch (IOException var6) {
         var6.printStackTrace();
      }
   }

   public void restoreLicenseBackUp() {
      LOGGER.info("license restoration  " + restorationCount);
      if (restorationCount == 0) {
         restorationCount++;
         RestoreBackUp rbackUp = new RestoreBackUp();
         rbackUp.licenseRestoreValidation(this.ntw, "keybkp", this.licenseFileDir, this.dir);
      }
   }

   public boolean changeTrialEdition(String trialFileName) {
      boolean validationResult = false;
      if (getInstance().getUserType().equals("T") && getInstance().getEvaluationDays() > 0L) {
         String upgradeTrialLicense = LUtil.getDir() + File.separator + "editionchange" + File.separator + trialFileName;
         validationResult = this.doValidation(LUtil.getDir(), "Evaluation User", upgradeTrialLicense, false, false);
         if (validationResult) {
            Validation.getInstance().copyLicenseFile(LUtil.getDir(), upgradeTrialLicense);
         }
      }

      return validationResult;
   }

   public int getRestoreRetryCount() {
      return restorationCount;
   }

   public void applyLicense(String checkLicenseInClient, String productName, String licenseFile) throws Exception {
      String homeDir = System.getProperty("server.dir");
      Wield wield = getInstance();
      String freeXmlPath = homeDir + File.separatorChar + "lib" + File.separatorChar + "Free.xml";
      System.setProperty("IsWeb", "true");
      wield.setLocale("en", "US");
      wield.setBundleName("LicenseManager.properties");
      wield.setSearchPath(System.getProperty("server.home") + "/conf");
      if (checkLicenseInClient != null && checkLicenseInClient.equals("true")) {
         if (licenseFile == null || productName == null) {
            throw new IllegalArgumentException("Either the licence file or the ProuctName is InValid.");
         }

         System.setProperty("CheckLicenseInClient", checkLicenseInClient);
         System.setProperty("ProductName", productName);
         System.setProperty("LicenseValidator", licenseFile);
         Indication i = Indication.getInstance();
         i.deSerialize();
         if (!i.getFirstTimeUser()) {
            System.setProperty("WEB_LICENSE_CHECK", "true");
            wield.validateInvoke("License Agreement", homeDir, false, "lib", true);
         }
      } else {
         System.setProperty("CheckLicenseInClient", "false");
         wield.validateInvoke("License Agreement", homeDir, false, "lib", true);
      }

      if (!wield.isBare()) {
         File freeXmlFile = new File(freeXmlPath);
         if (freeXmlFile.exists()) {
            Validation valid = Validation.getInstance();
            valid.doValidation(homeDir, "Evaluation User", freeXmlPath, false);
            ConsoleOut.println("Your license has expired. Moving to free edition");
            valid.copyLicenseFile(homeDir, freeXmlPath);
         } else if (System.getProperty("CheckLicenseInClient").equals("false")) {
            System.setProperty("IsWeb", "false");
            wield.validateInvoke("License Agreement", homeDir, false, "lib", false);
            if (!wield.isBare()) {
               System.exit(0);
            }
         }
      } else {
         String userType = wield.getUserType();
         userType = userType == null ? "" : userType;
         if (userType.equals("R")) {
            ConsoleOut.println("This copy is licensed to " + wield.getCompanyName() + "\n");
         } else if (userType.equals("F")) {
            ConsoleOut.println("Free edition...\n");
         }
      }
   }

   public void applyLicense(String checkLicenseInClient, String productName, String licenseFile, String customValidator) throws Exception {
      if (customValidator != null) {
         ApplyLicense applyLicense = (ApplyLicense)Class.forName(customValidator).newInstance();
         applyLicense.applyLicense();
      } else {
         this.applyLicense(checkLicenseInClient, productName, licenseFile);
      }
   }

   public String getRenewalLink() {
      GetSalesLink gsl = new GetSalesLink();
      return gsl.getSalesLink();
   }

   public String getCustomUserType() {
      return this.ntw.getCustomUserType();
   }
}
