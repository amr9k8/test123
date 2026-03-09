package com.manageengine.ads.fw.license;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.adventnet.tools.prevalent.CMDClass;
import com.adventnet.tools.prevalent.Validation;
import com.adventnet.tools.prevalent.Wield;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class LicenseManager {
   private Validation validator = null;
   private Wield wield = null;
   private String existingLicenseFile = null;
   private String newLicenseFile = null;
   private String componentName = null;
   public static final String LICENSE_ALARM_SCHEDULER_NAME = "LICENSE_ALARM_SCHEDULER_NAME";
   public static final String INSTA_NOTIFICATION_SCHEDULER_NAME = "INSTA_NOTIFICATION_SCHEDULER_NAME";
   public static final String DOWNTIME_NOTIFICATION_SCHEDULER_NAME = "DOWNTIME_NOTIFICATION_SCHEDULER_NAME";
   private static Logger logger = Logger.getLogger("ADSLogger");

   public LicenseManager() throws Exception {
   }

   public LicenseManager(String componentName, String fileContent) throws Exception {
      try {
         String serverHome = System.getProperty("user.dir");
         String directory = new String(serverHome + File.separator + "license");
         String fileName = "ManageEngineLicense.xml";
         this.newLicenseFile = this.storeToFile(directory, fileName, fileContent);
         this.componentName = componentName;
      } catch (Exception var6) {
         throw new Exception(var6.getMessage());
      }
   }

   private String storeToFile(String directory, String fileName, String fileContent) throws Exception {
      BufferedWriter out = null;

      String var8;
      try {
         File saveDir = new File(directory);
         if (!saveDir.exists()) {
            saveDir.mkdirs();
         }

         File saveFile = new File(directory + File.separator + fileName);
         FileWriter fstream = new FileWriter(saveFile);
         out = new BufferedWriter(fstream);
         out.write(fileContent);
         out.close();
         var8 = saveFile.getAbsolutePath();
      } catch (Exception var17) {
         throw new Exception(var17.getMessage());
      } finally {
         try {
            if (out != null) {
               out.close();
            }
         } catch (Exception var16) {
            logger.log(Level.INFO, " ", (Throwable)var16);
         }
      }

      return var8;
   }

   public boolean isValidateLicense() throws Exception {
      try {
         String serverHome = System.getProperty("user.dir");
         this.existingLicenseFile = serverHome + File.separator + ".." + File.separator;
         CMDClass cmd = new CMDClass();
         this.wield = Wield.getInstance();
         this.validator = Validation.getInstance();
         String user = (String)cmd.getUserList(this.newLicenseFile).elementAt(0);
         if (this.wield.doValidation(this.existingLicenseFile, user, this.newLicenseFile, false, true)) {
            return true;
         } else {
            this.wield.validateInvoke(this.componentName);
            logger.log(Level.SEVERE, "Invalid License File! Component Name : " + this.componentName);
            throw new Exception("ads.header.tab_component.license.invalid_license");
         }
      } catch (Exception var4) {
         throw new Exception(var4.getMessage());
      }
   }

   public void applyLicense() throws Exception {
      try {
         this.validator.copyLicenseFile(this.existingLicenseFile, this.newLicenseFile);
         this.wield.validateInvoke(this.componentName);
      } catch (Exception var2) {
         throw new Exception(var2.getMessage());
      }
   }

   public String getLicenseFileLocation() {
      return this.newLicenseFile;
   }

   public String getLicenseComponentName() {
      return this.componentName;
   }

   public static JSONObject getLicenseDetails() {
      JSONObject licenseDetails = new JSONObject();

      try {
         Wield licenseObj = Wield.getInstance();
         String licenseType = licenseObj.getLicenseTypeString();
         String licenseCode = getLicenseCode();
         String licenseTo = licenseObj.getCompanyName();
         String userType = licenseObj.getUserType();
         String productName = licenseObj.getProductName();
         String expiryDate = licenseObj.getEvaluationExpiryDate();
         String licenseMailID = null;
         String country = null;
         long daysToExpire = licenseObj.getEvaluationDays();

         try {
            Date date = new SimpleDateFormat("yyyy MM dd").parse(expiryDate);
            expiryDate = new SimpleDateFormat("MMM dd, yyyy").format(date.getTime());
         } catch (Exception var19) {
            logger.log(Level.INFO, "In getLicenseDetails() method. Error occurred while parsing expiryDate: " + expiryDate);
         }

         if (licenseCode.equals("F")) {
            licenseDetails.put("DAYS_TO_EXPIRE", -1L);
            licenseType = "ads.header.tab_component.license.free_edition";
         } else if (licenseCode.equals("T")) {
            licenseDetails.put("EXPIRY_DATE", expiryDate);
            if (!"never".equalsIgnoreCase(expiryDate)) {
               licenseDetails.put("DAYS_TO_EXPIRE", getDaysToExpire(licenseObj));
            }

            licenseType = "ads.header.tab_component.license.eval_edition";
         } else if (licenseCode.equals("R")) {
            licenseDetails.put("LICENSE_TO", licenseTo);
            if (!"never".equalsIgnoreCase(expiryDate)) {
               licenseDetails.put("DAYS_TO_EXPIRE", getDaysToExpire(licenseObj));
            } else {
               licenseDetails.put("DAYS_TO_EXPIRE", getAMSDaysToExpire(licenseObj));
            }

            licenseDetails.put("EXPIRY_DATE", expiryDate);

            try {
               licenseMailID = licenseObj.getModuleProperties("LicenseDetails").getProperty("PrimaryContact");
               country = licenseObj.getModuleProperties("LicenseDetails").getProperty("country");
            } catch (Exception var18) {
               logger.log(Level.INFO, " ", (Throwable)var18);
            }
         }

         if ("never".equalsIgnoreCase(expiryDate)) {
            String amsExpiryDate = licenseObj.getAMSExpiry();
            LicenseAdapter licenseAdapter = (LicenseAdapter)ObjectFactory.getInstance().getImpl("LICENSE_ADAPTER");
            if (amsExpiryDate == null && licenseAdapter != null) {
               amsExpiryDate = licenseAdapter.getAMSExpiryDate(licenseObj);
            }

            try {
               Date date = new SimpleDateFormat("yyyy-MM-dd").parse(amsExpiryDate);
               amsExpiryDate = new SimpleDateFormat("MMM dd, yyyy").format(date.getTime());
            } catch (Exception var17) {
               logger.log(Level.INFO, "In getLicenseDetails() method. Error occurred while parsing AMSExpiryDate: " + amsExpiryDate);
            }

            licenseDetails.put("AMS_EXPIRY_DATE", amsExpiryDate);
         }

         licenseDetails.put("VERSION", CommonUtil.getProductVerion());
         licenseDetails.put("BUILD_NO", CommonUtil.getBuildNumber());
         licenseDetails.put("PRODUCT_NAME", productName);
         licenseDetails.put("LICENSE_TYPE", licenseType);
         licenseDetails.put("LICENSE_TYPE_CODE", licenseCode);
         licenseDetails.put("LICENSE_MAIL_ID", licenseMailID);
         licenseDetails.put("COUNTRY", country);
         licenseDetails.put("PRODUCT_CID", CommonUtil.getCustomerId());
         JSONObject componentDetails = new JSONObject();

         for (String moduleName : licenseObj.getAllModules()) {
            componentDetails.put(moduleName, CommonUtil.getJSONString(licenseObj.getModuleProperties(moduleName)));
            if (moduleName.equalsIgnoreCase("SupportType")) {
               JSONObject supportType = new JSONObject(CommonUtil.getJSONString(licenseObj.getModuleProperties(moduleName)));
               if (supportType.optString("Type").equalsIgnoreCase("Premium")) {
                  licenseDetails.put("IS_PREMIUM_SUPPORT_LICENSE", true);
               }
            }
         }

         licenseDetails.put("COMPONENT_DETAILS", componentDetails);
      } catch (Exception var20) {
         logger.log(Level.INFO, " ", (Throwable)var20);
      }

      return licenseDetails;
   }

   public static String getLicenseCode() {
      Wield wield = Wield.getInstance();
      String licenseTypeCode = wield.getUserType();
      if (licenseTypeCode == null || !licenseTypeCode.equals("R") && !licenseTypeCode.equals("T")) {
         licenseTypeCode = "F";
      }

      return licenseTypeCode;
   }

   public static JSONObject getLicenseExpirySettings(String productName) {
      JSONObject licenseExpirySettings = null;

      try {
         Persistence per = CommonUtil.getPersistence();
         DataObject obj = per.get(
            Arrays.asList("ADSLicenseExpirySettings", "ADSProducts"), new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0)
         );
         if (obj.containsTable("ADSLicenseExpirySettings")) {
            licenseExpirySettings = new JSONObject();
            Row row = obj.getFirstRow("ADSLicenseExpirySettings");

            for (String col : row.getColumns()) {
               if (row.get(col) != null) {
                  licenseExpirySettings.put(col, row.get(col));
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }

      return licenseExpirySettings;
   }

   public static JSONObject getComponentDetails() {
      JSONObject licObj = new JSONObject();

      try {
         Wield licenseObj = Wield.getInstance();

         for (String moduleName : licenseObj.getAllModules()) {
            licObj.put(moduleName, CommonUtil.getJSONString(licenseObj.getModuleProperties(moduleName)));
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return licObj;
   }

   public static JSONObject getNotificationInterval() {
      JSONObject notificationInterval = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLicenseExpiration", "IS_ENABLED"), true, 0);
         c = c.or(Column.getColumn("ADSLicenseExpiration", "IS_PRIMARY"), true, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADSLicenseExpiration", c);
         if (!obj.isEmpty()) {
            notificationInterval = new JSONObject();
            Iterator iterator = obj.getRows("ADSLicenseExpiration");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               JSONObject interval = new JSONObject();

               for (String col : row.getColumns()) {
                  if (row.get(col) != null) {
                     interval.put(col, row.get(col));
                  }
               }

               notificationInterval.put(String.valueOf(row.get("DAYS")), interval);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }

      return notificationInterval;
   }

   private static long getDaysToExpire(Wield licenseObj) throws Exception {
      Long daysToExpire = licenseObj.getEvaluationDays();
      String expiryDate = licenseObj.getEvaluationExpiryDate();
      String todaysDate = null;

      try {
         Date date = new SimpleDateFormat("yyyy MM dd").parse(expiryDate);
         expiryDate = new SimpleDateFormat("MMM dd, yyyy").format(date.getTime());
         todaysDate = new SimpleDateFormat("MMM dd, yyyy").format(new Date());
      } catch (Exception var5) {
         logger.log(Level.INFO, "In getDaysToExpire() method. Error occurred while parsing expiryDate: " + expiryDate);
      }

      if (expiryDate.equals(todaysDate) || daysToExpire < 0L) {
         daysToExpire = -1L;
      }

      return daysToExpire;
   }

   public static String storeParentAppLicense(String parentLicense) throws Exception {
      File licenseFile = new File(getParentAppLicenseFile());
      FileUtils.writeStringToFile(licenseFile, parentLicense, "UTF-8");
      return licenseFile.getCanonicalPath();
   }

   public static String storeParentAppLicense(File parentLicenseFile) throws Exception {
      File licenseFile = new File(getParentAppLicenseFile());
      FileUtils.copyFile(parentLicenseFile, licenseFile);
      return licenseFile.getCanonicalPath();
   }

   public static String getProductComponentName(String productName) {
      try {
         JSONObject productDetails = CommonUtil.getADSProductDetails(productName);
         return productDetails.optString("COMPONENT_NAME", null);
      } catch (Exception var3) {
         var3.printStackTrace();
         return null;
      }
   }

   public static String getParentAppComponentName() {
      return getProductComponentName(CommonUtil.getParentAppName());
   }

   public static String getParentAppLicenseFile() throws Exception {
      String serverHome = System.getProperty("server.home");
      String parentAppName = CommonUtil.getParentAppName() != null
         ? CommonUtil.getParentAppName().trim()
         : CommonUtil.getProductParamValue("DEFAULT_LIC_PARENT_APP").trim();
      String licenseFileName = serverHome + File.separator + "conf" + File.separator + parentAppName + "_License.xml";
      File licenseFile = SecurityFileUtil.getFile(licenseFileName, serverHome + File.separator + "conf" + File.separator);
      return licenseFile.getCanonicalPath();
   }

   public static JSONObject getParentAppLicense() throws Exception {
      JSONObject license = null;

      try {
         String licenseFileName = getParentAppLicenseFile();
         File licenseFile = new File(licenseFileName);
         if (licenseFile.exists()) {
            license = new JSONObject();
            LicenseXMLParser xmlParser = new LicenseXMLParser(licenseFileName);
            DataObject dataObject = CommonUtil.getPersistence().get("ADSProducts", (Criteria)null);
            if (!dataObject.isEmpty()) {
               license.put("PARENT_LICENSE", FileUtils.readFileToString(licenseFile));
               Iterator<Row> it = dataObject.getRows("ADSProducts", (Criteria)null);

               while (it.hasNext()) {
                  Row row = it.next();
                  String productName = (String)row.get("PRODUCT_NAME");
                  String componentName = (String)row.get("COMPONENT_NAME");
                  if (xmlParser.isComponentPresent(componentName)) {
                     license.put(productName, xmlParser.getComponentLicense(componentName));
                  } else if (xmlParser.isComponentPresent(productName)) {
                     license.put(productName, xmlParser.getComponentLicense(productName));
                  }
               }
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return license;
   }

   public static JSONObject applyParentAppLicense() {
      JSONObject status = new JSONObject();

      try {
         JSONObject parentAppLicense = getParentAppLicense();
         DataObject dao = CommonUtil.getPersistence().get("ADSProducts", (Criteria)null);
         dao.sortRows("ADSProducts", new SortColumn[]{new SortColumn(new Column("ADSProducts", "PRIORITY_ID"), true)});
         if (dao.containsTable("ADSProducts")) {
            Iterator iter = dao.getRows("ADSProducts");

            while (iter.hasNext()) {
               Row r = (Row)iter.next();
               String productName = (String)r.get("PRODUCT_NAME");

               try {
                  if (CommonUtil.isProductIntegrated(productName)) {
                     boolean isAPIPresent = RestAPIUtil.checkApiExists(CommonUtil.getProductId(productName), "UPGRADE_BUNDLED_LICENSE");
                     if (isAPIPresent && !productName.equals(CommonUtil.getProductName())) {
                        String responseResult = applyBundledParentLicense(productName, parentAppLicense.optString("PARENT_LICENSE", null));
                        status.put(
                           productName,
                           responseResult.equalsIgnoreCase("Success") ? responseResult : "ads.header.tab_component.license.invalid_component_license"
                        );
                     } else {
                        String license = parentAppLicense.optString(productName, null);
                        if (!productName.equals(CommonUtil.getProductName()) && parentAppLicense.has(productName)) {
                           String responseResult = applyProductLicense(productName, license);
                           status.put(
                              productName,
                              responseResult.equalsIgnoreCase("Success") ? responseResult : "ads.header.tab_component.license.invalid_component_license"
                           );
                        }
                     }
                  }
               } catch (Exception var9) {
                  if (RestAPIUtil.isAuthorizationFailed(var9.getMessage())) {
                     status.put(productName, "ads.restapi.error.user_not_authorized");
                  } else {
                     status.put(productName, "ads.header.tab_component.license.component_unable_to_upgrade");
                  }
               }
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return status;
   }

   public static String getProductLicense(String productName) {
      try {
         JSONObject parentAppLicense = getParentAppLicense();
         String componentName = getProductComponentName(productName);
         if (parentAppLicense.has(componentName)) {
            return parentAppLicense.optString(componentName, null);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return null;
   }

   public static boolean isProductLicensePresent(String productName) {
      try {
         JSONObject parentAppLicense = getParentAppLicense();
         String componentName = getProductComponentName(productName);
         return parentAppLicense.has(componentName);
      } catch (Exception var3) {
         var3.printStackTrace();
         return false;
      }
   }

   public static String applyProductLicense(String productName, String license) throws Exception {
      String responseResult = "";
      Long productId = CommonUtil.getProductId(productName);
      Properties params = new Properties();
      params.put("license", license);
      JSONObject parentAppLicense = getParentAppLicense();
      if (parentAppLicense != null && parentAppLicense.has(productName)) {
         params.put("parentAppLicense", parentAppLicense.toString());
      }

      RestAPI api = new RestAPI();
      api.execute(productId, "UPGRADE_LICENSE", params);
      responseResult = api.getResponseText();
      logger.log(Level.INFO, "applyProductLicense(" + productName + ") : responseResult : " + responseResult);
      return responseResult;
   }

   public static String getComponentLicense(LicenseXMLParser xmlParser, String productName) throws Exception {
      String componentLicense = null;

      try {
         JSONObject productDetails = CommonUtil.getADSProductDetails(productName);
         Long productId = productDetails.getLong("PRODUCT_ID");
         Boolean isComponentEnabled = productDetails.getBoolean("IS_ENABLED");
         Boolean isParentProduct = productDetails.getBoolean("IS_PRIMARY_PRODUCT");
         if (xmlParser.isComponentPresent(productName) && isComponentEnabled) {
            componentLicense = xmlParser.getComponentLicense(productName);
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in getComponentsLicense:" + var7.getMessage());
      }

      return componentLicense;
   }

   public static String getPropertyValue(String component, String property) {
      String propValue = "";

      try {
         Wield licenseObj = Wield.getInstance();
         propValue = licenseObj.getModuleProperties(component).getProperty(property);
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      return propValue;
   }

   public static JSONObject getPrimaryNotificationInterval() {
      JSONObject notificationInterval = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLicenseExpiration", "IS_PRIMARY"), true, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADSLicenseExpiration", c);
         if (!obj.isEmpty()) {
            notificationInterval = new JSONObject();
            Iterator iterator = obj.getRows("ADSLicenseExpiration");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               JSONObject interval = new JSONObject();

               for (String col : row.getColumns()) {
                  if (row.get(col) != null) {
                     interval.put(col, row.get(col));
                  }
               }

               notificationInterval.put(String.valueOf(row.get("DAYS")), interval);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }

      return notificationInterval;
   }

   public static void setLicenseExpiryDays(JSONArray noOfDays) {
      try {
         JSONObject interval = getPrimaryNotificationInterval();
         DataObject obj = CommonUtil.getPersistence().constructDataObject();

         for (int i = 0; i < noOfDays.length(); i++) {
            int days = noOfDays.getInt(i);
            Iterator<String> it = interval.keys();
            Row r = new Row("ADSLicenseExpiration");

            while (true) {
               if (it.hasNext()) {
                  int day = Integer.parseInt(it.next());
                  if ((days == 1 || day == 1 || days <= 0 || day <= 0) && (days != 0 || day != 0) && (days >= 0 || day >= 0) && (days != 1 || day != 1)) {
                     continue;
                  }

                  JSONObject config = interval.getJSONObject(String.valueOf(day));
                  r.set("SUBJECT", config.optString("SUBJECT", null));
                  r.set("CONTENT", config.optString("CONTENT", null));
                  r.set("SUBJECT_AMS", config.optString("SUBJECT_AMS", null));
                  r.set("CONTENT_AMS", config.optString("CONTENT_AMS", null));
                  r.set("TEMPLATE_ID", config.getLong("TEMPLATE_ID"));
                  r.set("TEMPLATE_ID_AMS", config.getLong("TEMPLATE_ID_AMS"));
               }

               r.set("DAYS", noOfDays.getInt(i));
               obj.addRow(r);
               break;
            }
         }

         Criteria c = new Criteria(Column.getColumn("ADSLicenseExpiration", "IS_PRIMARY"), false, 0);
         CommonUtil.getPersistence().delete(c);
         CommonUtil.getPersistence().add(obj);
         UpdateQuery s = new UpdateQueryImpl("ADSLicenseExpiration");
         Criteria cri = new Criteria(new Column("ADSLicenseExpiration", "IS_PRIMARY"), true, 0);
         s.setCriteria(cri);
         s.setUpdateColumn("IS_ENABLED", false);
         CommonUtil.getPersistence().update(s);
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }
   }

   public static void resetSentExpiryMail() {
      try {
         UpdateQuery s = new UpdateQueryImpl("ADSLicenseExpiration");
         Criteria cri = new Criteria(new Column("ADSLicenseExpiration", "IS_MAIL_SENT"), true, 0);
         s.setCriteria(cri);
         s.setUpdateColumn("IS_MAIL_SENT", false);
         CommonUtil.getPersistence().update(s);
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }
   }

   public static void setSentExpiryMail(Long days) {
      try {
         UpdateQuery s = new UpdateQueryImpl("ADSLicenseExpiration");
         Criteria cri = new Criteria(new Column("ADSLicenseExpiration", "DAYS"), days, 4);
         cri = cri.and(new Criteria(new Column("ADSLicenseExpiration", "IS_ENABLED"), true, 0));
         s.setCriteria(cri);
         s.setUpdateColumn("IS_MAIL_SENT", true);
         CommonUtil.getPersistence().update(s);
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }
   }

   public static void purgeParentAppLicenseFile() {
      try {
         String parentAppName = CommonUtil.getParentAppName() != null
            ? CommonUtil.getParentAppName().trim()
            : CommonUtil.getProductParamValue("DEFAULT_LIC_PARENT_APP").trim();
         String licenseFileName = System.getProperty("server.home") + File.separator + "conf" + File.separator + parentAppName + "_License.xml";
         File file = SecurityFileUtil.getFile(licenseFileName, System.getProperty("server.home") + File.separator + "conf");
         if (file.exists()) {
            FileUtils.forceDelete(file);
            logger.log(Level.INFO, "parentAppLicense file deleted");
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }
   }

   public static JSONObject getValidComponentLicense(String licensePath) {
      JSONObject componentLicense = new JSONObject();

      try {
         LicenseXMLParser xmlParser = new LicenseXMLParser(licensePath);
         String productName = CommonUtil.getProductName();
         String productComponent = CommonUtil.getADSProductDetails(productName).optString("COMPONENT_NAME", null);
         if (xmlParser.isComponentPresent(productName)) {
            componentLicense.put("COMPONENT_NAME", productName);
            componentLicense.put("COMPONENT_LICENSE", xmlParser.getComponentLicense(productName));
            return componentLicense;
         }

         if (xmlParser.isComponentPresent(productComponent)) {
            componentLicense.put("COMPONENT_NAME", productName);
            componentLicense.put("COMPONENT_LICENSE", xmlParser.getComponentLicense(productComponent));
            return componentLicense;
         }

         String tableName = "ADSSecondaryLicComponents";
         Table baseTable = new Table("ADSProducts");
         Table componentTable = new Table(tableName);
         SelectQuery sq = new SelectQueryImpl(baseTable);
         Column componentCols = Column.getColumn(tableName, "*");
         Column productCols = Column.getColumn("ADSProducts", "*");
         ArrayList colList = new ArrayList();
         colList.add(componentCols);
         colList.add(productCols);
         sq.addSelectColumns(colList);
         sq.addJoin(new Join(baseTable, componentTable, new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 2));
         sq.addSortColumn(new SortColumn(Column.getColumn(tableName, "PRIORITY_ID"), true));
         DataObject componentDO = CommonUtil.getPersistence().get(sq);
         Iterator rowsIterator = componentDO.getRows("ADSProducts");

         while (rowsIterator.hasNext()) {
            Row row = (Row)rowsIterator.next();
            String componentName = (String)row.get("PRODUCT_NAME");
            String adsComponentName = (String)row.get("COMPONENT_NAME");
            if (xmlParser.isComponentPresent(componentName)) {
               componentLicense.put("COMPONENT_NAME", componentName);
               componentLicense.put("COMPONENT_LICENSE", xmlParser.getComponentLicense(componentName));
               return componentLicense;
            }

            if (xmlParser.isComponentPresent(adsComponentName)) {
               componentLicense.put("COMPONENT_NAME", componentName);
               componentLicense.put("COMPONENT_LICENSE", xmlParser.getComponentLicense(adsComponentName));
               return componentLicense;
            }
         }
      } catch (Exception var17) {
         logger.log(Level.INFO, "Exception while parsing parent license: ", (Throwable)var17);
      }

      return componentLicense;
   }

   public static String applyBundledParentLicense(String productName, String appliedLicense) throws Exception {
      String responseResult = "";
      Long productId = CommonUtil.getProductId(productName);
      Properties params = new Properties();
      if (appliedLicense == null) {
         String licenseFileName = getParentAppLicenseFile();
         File licenseFile = new File(licenseFileName);
         appliedLicense = licenseFile.exists() ? FileUtils.readFileToString(licenseFile) : appliedLicense;
      }

      if (appliedLicense != null && RestAPIUtil.checkApiExists(productId, "UPGRADE_BUNDLED_LICENSE")) {
         params.put("PARENT_LICENSE", appliedLicense);
         RestAPI api = new RestAPI();
         api.execute(productId, "UPGRADE_BUNDLED_LICENSE", params);
         responseResult = api.getResponseText();
         logger.log(Level.INFO, "applyBundledParentLicense(" + productName + ") : responseResult : " + responseResult);
         return responseResult;
      } else {
         return responseResult;
      }
   }

   public static Long getAMSDaysToExpire(Wield licenseObj) {
      Long daysToExpire = null;

      try {
         Date amsExpiryDate = getAMSExpiryDate(licenseObj);
         if (amsExpiryDate != null) {
            Date currentDate = new Date();
            Long diff = amsExpiryDate.getTime() - currentDate.getTime();
            daysToExpire = diff / 86400000L;
            if (amsExpiryDate.compareTo(currentDate) < 0 || daysToExpire < 0L) {
               daysToExpire = -1L;
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception while calculating AMS expiry days: ", (Throwable)var5);
      }

      return daysToExpire;
   }

   public static Date getAMSExpiryDate(Wield licenseObj) {
      Date amsExpiryDate = null;

      try {
         if (licenseObj == null) {
            licenseObj = Wield.getInstance();
         }

         String amsExpiryDateStr = licenseObj.getAMSExpiry();
         LicenseAdapter licenseAdapter = (LicenseAdapter)ObjectFactory.getInstance().getImpl("LICENSE_ADAPTER");
         if (amsExpiryDateStr == null && licenseAdapter != null) {
            amsExpiryDateStr = licenseAdapter.getAMSExpiryDate(licenseObj);
         }

         if (amsExpiryDateStr != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
            amsExpiryDate = sdf.parse(amsExpiryDateStr);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception while getting AMS expiry date: ", (Throwable)var5);
      }

      return amsExpiryDate;
   }
}
