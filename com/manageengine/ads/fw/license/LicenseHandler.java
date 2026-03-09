package com.manageengine.ads.fw.license;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.tools.prevalent.Wield;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.authentication.AuthObject;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.util.FileUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.license.promotion.LicensePromotionHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.io.File;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class LicenseHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static JSONArray appliedComponents = null;
   private static JSONArray failedComponents = null;
   private static JSONArray failedComponentsDetails = null;
   private static JSONArray availableComponents = null;
   private static JSONArray availableComponentsDetails = null;
   private static JSONObject components = null;
   private static JSONObject alternateComponents = null;

   public static boolean isComponentPresent(String componentName) {
      return Wield.getInstance().isModulePresent(componentName);
   }

   public static boolean isLicensePurchased() {
      return "R".equals(LicenseManager.getLicenseCode());
   }

   public static boolean isAnyProductLicensed() {
      try {
         JSONObject componentsDetails = getComponentDetails();
         Iterator it = componentsDetails.keys();

         while (it.hasNext()) {
            JSONObject component = componentsDetails.getJSONObject(it.next().toString());
            if (component.getBoolean("IS_INTEGRATED") && (!component.has("LICENSE_TYPE_CODE") || component.optString("LICENSE_TYPE_CODE").equals("R"))) {
               return true;
            }
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in isAnyProductLicensed:" + var3.getMessage());
      }

      return false;
   }

   public static String upgrade(JSONObject licenseJson) throws Exception {
      appliedComponents = new JSONArray();
      failedComponents = new JSONArray();
      failedComponentsDetails = new JSONArray();
      availableComponents = new JSONArray();
      availableComponentsDetails = new JSONArray();
      new JSONArray();
      boolean isParentLicenseSaved = false;
      File browsedLicenseFile = (File)licenseJson.opt("FILE");
      String browsedLicenseFileName = licenseJson.optString("FILE_NAME");
      boolean isValidfileExtension = FileUtil.validateFileExtension(
         browsedLicenseFileName, "LICENSE_FILE", "xml", 1000L, new String[]{"xml"}, null, "^[a-zA-Z0-9.\\-_ ()@]{0,255}$"
      );
      LicenseAdapter licenseAdapter = (LicenseAdapter)ObjectFactory.getInstance().getImpl("LICENSE_ADAPTER");
      if (isValidfileExtension && (licenseAdapter == null || licenseAdapter.preLicenseUpgrade(licenseJson))) {
         String serverHome = System.getProperty("user.dir");
         String directory = new String(serverHome + File.separator + "license");
         String licenseFileDir = com.manageengine.ads.fw.onpremise.util.FileUtil.storeFile(browsedLicenseFile, browsedLicenseFile.getName(), directory);

         JSONArray componentNames;
         try {
            LicenseXMLParser xmlParser = new LicenseXMLParser(licenseFileDir);
            String parentAppLicense = xmlParser.getParentAppLicense();
            if (parentAppLicense != null) {
               isParentLicenseSaved = true;
               String licenseFile = LicenseManager.storeParentAppLicense(parentAppLicense);
               xmlParser = new LicenseXMLParser(licenseFile);
            }

            applyLicense(xmlParser);
            if (appliedComponents.length() > 0 && xmlParser.isComponentPresent(LicenseManager.getParentAppComponentName()) && !isParentLicenseSaved) {
               LicenseManager.storeParentAppLicense(new File(licenseFileDir));
               isParentLicenseSaved = true;
            }

            applyComponentsLicense(xmlParser, isParentLicenseSaved);
            if (licenseAdapter != null) {
               JSONObject requestParams = new JSONObject();
               requestParams.put("LICENSE_JSON", licenseJson);
               requestParams.put("APPLIED_LICENSE_COMPONENTS", appliedComponents);
               licenseAdapter.postLicenseUpgrade(requestParams);
            }

            componentNames = getPurchasedComponentNames(licenseFileDir);
            com.manageengine.ads.fw.onpremise.util.FileUtil.deleteFile(licenseFileDir);
         } catch (Exception var13) {
            com.manageengine.ads.fw.onpremise.util.FileUtil.deleteFile(licenseFileDir);
            out.log(Level.SEVERE, "Exception while upgrading the license file ", (Throwable)var13);
            throw new Exception(var13.getMessage());
         }

         if (failedComponents.length() > 0) {
            JSONObject licenseResult = new JSONObject();
            licenseResult.put("FAILED_COMPONENTS", failedComponents);
            licenseResult.put("FAILED_COMPONENTS_DETAILS", failedComponentsDetails);
            if (availableComponents.length() > 0) {
               licenseResult.put("AVAILABLE_COMPONENTS", availableComponents);
               licenseResult.put("AVAILABLE_COMPONENTS_DETAILS", availableComponentsDetails);
            }

            if (appliedComponents.length() > 0) {
               licenseResult.put("SUCCESS_COMPONENTS", appliedComponents);
            }

            licenseResult.put("ALL_COMPONENT_NAMES", componentNames);
            throw new Exception(licenseResult.toString());
         }

         if (appliedComponents.length() > 0) {
            return appliedComponents.toString();
         }
      }

      return null;
   }

   public static boolean upgradeComponentLicense(LicenseXMLParser xmlParser) throws Exception {
      boolean status = false;
      String productName = CommonUtil.getProductName();
      JSONObject productDetails = CommonUtil.getADSProductDetails(productName);
      String componentName = productDetails.optString("COMPONENT_NAME", null);
      if (xmlParser.isComponentPresent(componentName)) {
         String license = xmlParser.getComponentLicense(componentName);
         LicenseManager licenseManager = new LicenseManager(componentName, license);
         licenseManager.isValidateLicense();
         licenseManager.applyLicense();
         status = true;
      }

      return status;
   }

   public static boolean applyLicense(LicenseXMLParser xmlParser) throws Exception {
      boolean status = false;
      String productName = CommonUtil.getProductName();
      JSONObject productDetails = CommonUtil.getADSProductDetails(productName);
      String componentName = productDetails.optString("COMPONENT_NAME", null);
      Long productId = productDetails.getLong("PRODUCT_ID");

      try {
         if (xmlParser.isComponentPresent(componentName)) {
            String license = xmlParser.getComponentLicense(componentName);
            LicenseManager licenseManager = new LicenseManager(componentName, license);
            licenseManager.isValidateLicense();
            licenseManager.applyLicense();
            if (appliedComponents != null) {
               appliedComponents.put(productId.toString());
            }

            status = true;
         }
      } catch (Exception var8) {
         out.log(Level.INFO, "Unable to upgrade in \"" + componentName + "\"", (Throwable)var8);
         failedComponents.put(productId.toString());
         failedComponentsDetails.put(new JSONObject().put(productId.toString(), "ads.header.tab_component.license.invalid_component_license"));
      }

      return status;
   }

   private static String applyAlternateComponentLicense(String productName, JSONObject componentVsLicense) {
      String responseResult = "";

      try {
         JSONObject productDetails = CommonUtil.getADSProductDetails(productName);
         String componentName = productDetails.optString("COMPONENT_NAME", null);
         Long productId = productDetails.getLong("PRODUCT_ID");
         if (alternateComponents.has(componentName)) {
            JSONArray alternateComponentLicenses = alternateComponents.getJSONArray(componentName);

            for (int i = 0; i < alternateComponentLicenses.length(); i++) {
               String alternateComponentName = alternateComponentLicenses.optString(i, null);
               if (componentVsLicense.has(alternateComponentName)) {
                  boolean isUserNotAuthorized = false;

                  try {
                     String componentLicense = componentVsLicense.optString(alternateComponentName, null);
                     responseResult = LicenseManager.applyProductLicense(productName, componentLicense);
                     if ("Success".equalsIgnoreCase(responseResult)) {
                        return responseResult;
                     }
                  } catch (Exception var11) {
                     responseResult = "Failure";
                     out.log(Level.INFO, "Unable to apply \"" + alternateComponentName + "\" in " + productName, (Throwable)var11);
                     if (RestAPIUtil.isAuthorizationFailed(var11.getMessage())) {
                        isUserNotAuthorized = true;
                     }
                  }

                  failedComponents.put(productId.toString());
                  if (isUserNotAuthorized) {
                     failedComponentsDetails.put(new JSONObject().put(productId.toString(), "ads.restapi.error.user_not_authorized"));
                  } else if (responseResult.equalsIgnoreCase("Failure")) {
                     failedComponentsDetails.put(new JSONObject().put(productId.toString(), "ads.header.tab_component.license.component_unable_to_upgrade"));
                  } else if (!responseResult.equalsIgnoreCase("")) {
                  }
               }
            }
         }
      } catch (Exception var12) {
         out.log(Level.INFO, "Exception in applyAlternateComponentLicense:", (Throwable)var12);
      }

      return responseResult;
   }

   public static void applyComponentsLicense(LicenseXMLParser xmlParser, boolean isBundledLicense) throws Exception {
      try {
         JSONObject componentVsLicense = getComponentsLicense(xmlParser);
         SelectQuery sq = new SelectQueryImpl(Table.getTable("ADSProducts"));
         sq.addSelectColumn(Column.getColumn("ADSProducts", "*"));
         sq.addSortColumn(new SortColumn("ADSProducts", "PRIORITY_ID", true));
         DataObject dao = CommonUtil.getPersistence().get(sq);
         JSONArray productList = JSONUtil.getTableDataAsJSON(dao, "ADSProducts");
         String appliedLicense = xmlParser.getLicense();

         for (int i = 0; i < productList.length(); i++) {
            JSONObject productDetails = productList.getJSONObject(i);
            String componentName = productDetails.optString("COMPONENT_NAME", null);
            String productName = productDetails.optString("PRODUCT_NAME", null);
            Long productId = productDetails.getLong("PRODUCT_ID");
            if (components.has(componentName) && CommonUtil.isProductIntegrated(productName)) {
               String responseResult = "Success";

               try {
                  boolean isAPIPresent = RestAPIUtil.checkApiExists(productId, "UPGRADE_BUNDLED_LICENSE");
                  if (!componentVsLicense.has(componentName)) {
                     try {
                        responseResult = isAPIPresent && isBundledLicense
                           ? LicenseManager.applyBundledParentLicense(productName, appliedLicense)
                           : applyAlternateComponentLicense(productName, componentVsLicense);
                        if (!"Success".equalsIgnoreCase(responseResult)) {
                           out.log(Level.INFO, "Invalid License File! unable to apply Alternate component, in Component Name : " + componentName);
                           continue;
                        }
                     } catch (Exception var15) {
                        out.log(Level.INFO, "Unable to upgrade Alternate component  in \"" + componentName + "\"", (Throwable)var15);
                        continue;
                     }
                  } else {
                     String componentLicense = componentVsLicense.optString(componentName, null);
                     responseResult = isAPIPresent && isBundledLicense
                        ? LicenseManager.applyBundledParentLicense(productName, appliedLicense)
                        : LicenseManager.applyProductLicense(productName, componentLicense);
                  }

                  if (!"Success".equalsIgnoreCase(responseResult)) {
                     out.log(Level.INFO, "Invalid License File! Component Name : " + componentName);
                     failedComponents.put(productId.toString());
                     failedComponentsDetails.put(new JSONObject().put(productId.toString(), "ads.header.tab_component.license.invalid_component_license"));
                  } else {
                     appliedComponents.put(productId.toString());
                     JSONObject licenseDetails = xmlParser.getLicenseDetails(productName);
                     if (isBundledLicense
                        && licenseDetails.has("licenseusertype")
                        && !licenseDetails.optString("licenseusertype").equalsIgnoreCase("complement")) {
                        LicensePromotionHandler.updatePromotionStatus(new JSONObject().put(productName, false));
                     }
                  }
               } catch (Exception var16) {
                  out.log(Level.INFO, "Unable to upgrade in \"" + componentName + "\"", (Throwable)var16);
                  failedComponents.put(productId.toString());
                  if (RestAPIUtil.isAuthorizationFailed(var16.getMessage())) {
                     failedComponentsDetails.put(new JSONObject().put(productId.toString(), "ads.restapi.error.user_not_authorized"));
                  } else {
                     failedComponentsDetails.put(new JSONObject().put(productId.toString(), "ads.header.tab_component.license.component_unable_to_upgrade"));
                  }
               }
            }
         }
      } catch (Exception var17) {
         out.log(Level.INFO, "Exception in applyComponentsLicense:", (Throwable)var17);
      }
   }

   private static JSONObject getComponentsLicense(LicenseXMLParser xmlParser) throws Exception {
      JSONObject componentVsLicense = new JSONObject();

      try {
         Iterator it = components.keys();

         while (it.hasNext()) {
            String componentName = (String)it.next();
            String productName = components.optString(componentName, null);
            JSONObject productDetails = CommonUtil.getADSProductDetails(productName);
            Long productId = productDetails.getLong("PRODUCT_ID");
            Boolean isComponentEnabled = productDetails.getBoolean("IS_ENABLED");
            String licenseComponentName = productName;
            boolean isComponentNamePresent = false;
            if (xmlParser.isComponentPresent(componentName)) {
               isComponentNamePresent = true;
               licenseComponentName = componentName;
            }

            if ((isComponentNamePresent || xmlParser.isComponentPresent(licenseComponentName)) && isComponentEnabled) {
               String componentLicense = xmlParser.getComponentLicense(licenseComponentName);
               if (CommonUtil.isProductIntegrated(productName)) {
                  if (componentLicense != null) {
                     componentVsLicense.put(componentName, componentLicense);
                  } else {
                     failedComponents.put(productId.toString());
                     failedComponentsDetails.put(new JSONObject().put(productId.toString(), "ads.header.tab_component.license.invalid_component_license"));
                  }
               } else {
                  if (componentLicense != null) {
                     componentVsLicense.put(componentName, componentLicense);
                  }

                  availableComponents.put(productId.toString());
                  availableComponentsDetails.put(new JSONObject().put(productId.toString(), "ads.header.tab_component.license.component_not_integrated"));
                  failedComponents.put(productId.toString());
               }
            }
         }
      } catch (Exception var11) {
         out.log(Level.INFO, "Exception in getComponentsLicense:" + var11.getMessage());
      }

      return componentVsLicense;
   }

   public static void setLicenseMessage(HttpServletRequest request) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONObject licenseDetails = LicenseManager.getLicenseDetails();
         String licenseCode = licenseDetails.optString("LICENSE_TYPE_CODE", null);
         String expiryDate = licenseDetails.optString("EXPIRY_DATE", null);
         long daysToExpire = licenseDetails.has("DAYS_TO_EXPIRE") ? licenseDetails.getLong("DAYS_TO_EXPIRE") : 0L;
         if (licenseCode.equals("T") || licenseCode.equals("R") && !"never".equalsIgnoreCase(expiryDate)) {
            if (daysToExpire <= 0L) {
               SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy");
               String todaysDate = sdf.format(new Date());
               if (!todaysDate.equals(expiryDate) && daysToExpire >= 0L) {
                  String temp = licenseCode.equals("T") ? "eval_license_going_to_expire_today" : "license_going_to_expire_today";
                  request.setAttribute("wLSTATUS", rb.getString("ads.header.tab_component.license." + temp));
               } else {
                  String temp = licenseCode.equals("T") ? "eval_license_expired_moving_free_edition" : "license_expired_moving_free_edition";
                  request.setAttribute("eLSTATUS", rb.getString("ads.header.tab_component.license." + temp));
               }
            } else if (0L < daysToExpire && daysToExpire <= 15L) {
               String temp = licenseCode.equals("T") ? "eval_license_expire_x_days" : "license_going_expire_x_days";
               temp = MessageFormat.format(rb.getString("ads.header.tab_component.license." + temp), daysToExpire);
               request.setAttribute("wLSTATUS", temp);
            } else if (licenseCode.equalsIgnoreCase("T")) {
               request.setAttribute("cLSTATUS", rb.getString("ads.header.tab_component.license.free_for_existing_customers"));
            }
         } else if (licenseCode.equals("F")) {
            request.setAttribute("eLSTATUS", rb.getString("ads.header.tab_component.license.common_license_expired_moving_free_edition"));
         }
      } catch (Exception var10) {
         out.log(Level.FINE, "", (Throwable)var10);
      }
   }

   public static JSONObject getLicenseDetails() {
      JSONObject licenseDetails = LicenseManager.getLicenseDetails();
      Wield licenseObj = Wield.getInstance();

      try {
         JSONArray purchasedComponents = new JSONArray();
         Iterator it = components.keys();

         while (it.hasNext()) {
            String componentName = (String)it.next();
            if (licenseObj.isModulePresent(componentName)) {
               purchasedComponents.put(componentName);
            }
         }

         licenseDetails.put("PURCHASED_COMPONENTS", purchasedComponents);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return licenseDetails;
   }

   public static JSONObject getComponentDetails() {
      JSONObject componentsDetails = new JSONObject();

      try {
         componentsDetails = getComponentDetails(null);
      } catch (Exception var2) {
         out.log(Level.FINE, "", (Throwable)var2);
      }

      return componentsDetails;
   }

   public static JSONObject getComponentDetails(HttpServletRequest request) {
      JSONObject componentsDetails = new JSONObject();

      try {
         JSONObject settings = JumpToHandler.getProductSettingsWOPC();
         Iterator it = components.keys();

         while (it.hasNext()) {
            String componentName = (String)it.next();

            try {
               JSONObject productInfo = CommonUtil.getADSProductDetails(components.optString(componentName, null));
               Long priorityId = productInfo.getLong("PRIORITY_ID");
               Long productId = productInfo.getLong("PRODUCT_ID");
               JSONObject productDetails = settings.getJSONObject(priorityId.toString());
               JSONObject responseResult = null;
               if (productDetails.has("IS_INTEGRATED") && productDetails.getBoolean("IS_INTEGRATED")) {
                  responseResult = getComponentDetails(request, productId);
               }

               responseResult = responseResult == null ? new JSONObject() : responseResult;
               responseResult.put("RUNNING_STATUS", JumpToHandler.testConnection(CommonUtil.getProductURL(productInfo.getLong("PRODUCT_ID")), 2500));
               responseResult.put("IS_INTEGRATED", productDetails.has("IS_INTEGRATED") ? productDetails.getBoolean("IS_INTEGRATED") : false);
               componentsDetails.put(componentName, responseResult);
            } catch (Exception var10) {
               out.log(Level.FINE, "Error Occured while fetching License Details of Component : " + componentName, (Throwable)var10);
            }
         }
      } catch (Exception var11) {
         out.log(Level.FINE, "", (Throwable)var11);
      }

      return componentsDetails;
   }

   public static JSONObject getComponentDetails(HttpServletRequest request, Long productId) {
      JSONObject responseResult = null;

      try {
         String locale = I18NUtil.getDefaultLocale().toString();
         if (request != null) {
            HttpSession session = request.getSession();
            AuthObject authObject = (AuthObject)session.getAttribute("AUTH_OBJECT");
            Long userId = authObject.getUserId();
            Long localeId = I18NUtil.getLocaleId(userId);
            locale = localeId != null ? I18NUtil.getLocale(localeId, request.getLocale()).toString() : I18NUtil.getLocale(request).toString();
         }

         Properties params = new Properties();
         params.put("locale", locale);
         RestAPI api = new RestAPI();
         api.execute(productId, "GET_LICENSE_DETAILS", params);
         responseResult = api.getResponseJSON();
      } catch (Exception var8) {
         out.log(Level.FINE, "", (Throwable)var8);
      }

      return responseResult;
   }

   public static JSONObject processLicenseDetails(HttpServletRequest request) {
      JSONObject status = new JSONObject();

      try {
         JSONArray licenseStatus = new JSONArray();
         JSONArray nonIntegratedPrimaryProduct = new JSONArray();
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONArray integratedProductsArray = JSONUtil.sortJSONArray(JumpToHandler.getProductSettingsWOP(request));
         JSONObject licenseComponentDetails = getComponentDetails(request);

         for (int i = 0; i < integratedProductsArray.length(); i++) {
            JSONObject productDetails = integratedProductsArray.getJSONObject(i);
            JSONObject component = new JSONObject();
            if (productDetails.has("IS_INTEGRATED") && productDetails.getBoolean("IS_INTEGRATED")) {
               try {
                  String componentName = productDetails.optString("COMPONENT_NAME", null);
                  JSONObject productLicenseDetails = licenseComponentDetails.has(componentName)
                     ? licenseComponentDetails.getJSONObject(componentName)
                     : new JSONObject();
                  int count = 1;
                  JSONObject sortedComponent = new JSONObject();
                  if (productLicenseDetails.has("COMPONENT_DETAILS")) {
                     String versionValue = MessageFormat.format(
                        rb.getString("ads.header.tab_component.license.build_version"),
                        productLicenseDetails.optString("VERSION", null),
                        productLicenseDetails.optString("BUILD_NO", null)
                     );
                     String licenseType = productLicenseDetails.optString("LICENSE_TYPE", null);
                     if (productLicenseDetails.optString("LICENSE_TYPE_CODE").equals("T")) {
                        licenseType = rb.getString("ads.header.tab_component.license.eval_edition");
                     } else if (productLicenseDetails.optString("LICENSE_TYPE_CODE").equals("F")) {
                        licenseType = rb.getString("ads.header.tab_component.license.free_edition");
                     }

                     if (productLicenseDetails.has("LICENSE_TO") && productLicenseDetails.optString("LICENSE_TYPE_CODE").equals("R")) {
                        sortedComponent.put(
                           String.valueOf(count++),
                           new JSONObject()
                              .put(
                                 rb.getString("ads.header.tab_component.license.license_to"),
                                 productLicenseDetails.optString("LICENSE_TO", new JSONObject().toString())
                              )
                        );
                     }

                     sortedComponent.put(String.valueOf(count++), new JSONObject().put(rb.getString("ads.header.tab_component.license.type"), licenseType));
                     if (productLicenseDetails.has("EXPIRY_DATE") && productLicenseDetails.optString("LICENSE_TYPE_CODE").equals("R")) {
                        String expiryDate = productLicenseDetails.optString("EXPIRY_DATE", null);
                        if ("never".equalsIgnoreCase(expiryDate)) {
                           expiryDate = rb.getString("ads.common.text.never");
                        }

                        sortedComponent.put(
                           String.valueOf(count++), new JSONObject().put(rb.getString("ads.header.tab_component.license.validity"), expiryDate)
                        );
                     }

                     if (productLicenseDetails.optString("LICENSE_TYPE_CODE").equals("R") && productLicenseDetails.has("AMS_EXPIRY_DATE")) {
                        sortedComponent.put(
                           String.valueOf(count++),
                           new JSONObject()
                              .put(rb.getString("ads.header.tab_component.ams_license.validity"), productLicenseDetails.optString("AMS_EXPIRY_DATE", null))
                        );
                     }

                     JSONObject compDetails = productLicenseDetails.getJSONObject("COMPONENT_DETAILS");
                     if (!productLicenseDetails.has("USAGE_DETAILS")) {
                        Iterator itr = compDetails.keys();

                        while (itr.hasNext()) {
                           String keys = (String)itr.next();
                           if (componentName.equalsIgnoreCase("Exchange Auditing") && compDetails.has("No. of Mailboxes")) {
                              sortedComponent.put(
                                 String.valueOf(count++),
                                 new JSONObject()
                                    .put(
                                       rb.getString("ads.header.tab_component.license.no_of_mailboxes"),
                                       compDetails.optString("No. of Mailboxes", new JSONObject().toString())
                                    )
                              );
                           } else {
                              sortedComponent.put(String.valueOf(count++), new JSONObject().put(keys, compDetails.optString(keys, new JSONObject().toString())));
                           }
                        }
                     } else {
                        int usageCount = 1;
                        JSONObject usageDetails = productLicenseDetails.getJSONObject("USAGE_DETAILS");
                        JSONObject sortedUsageDetails = new JSONObject();
                        Iterator itr = compDetails.keys();

                        while (itr.hasNext()) {
                           String keys = (String)itr.next();
                           if (usageDetails.has(keys)) {
                              String availableValue = compDetails.optString(keys, null);
                              String usedValue = usageDetails.optString(keys, null);
                              if ("unlimited".equalsIgnoreCase(availableValue)) {
                                 availableValue = rb.getString("ads.common.text.unlimited");
                              }

                              sortedUsageDetails.put(String.valueOf(usageCount++), new JSONObject().put(keys, new JSONObject().put(availableValue, usedValue)));
                           }
                        }

                        component.put("USAGE_DETAILS", sortedUsageDetails);
                     }

                     component.put("DISPLAY_DETAILS", sortedComponent);
                     component.put("PRODUCT_VERSION", versionValue);
                  } else if (productLicenseDetails.has("RUNNING_STATUS") && productLicenseDetails.getBoolean("RUNNING_STATUS")) {
                     if (productLicenseDetails.has("STATUS_MESSAGE")
                        && productLicenseDetails.optString("STATUS_MESSAGE").equals("ads.restapi.error.api_not_found")) {
                        component.put("STATUS", rb.getString("ads.header.tab_component.license.not_compatible"));
                     } else if (RestAPIUtil.isAuthorizationFailed(productLicenseDetails)) {
                        component.put("UNAUTHORIZED", true);
                     } else {
                        component.put("STATUS", rb.getString("ads.header.tab_component.license.info_not_available"));
                     }
                  } else {
                     component.put("STATUS", rb.getString("ads.header.tab_component.license.component_down"));
                  }

                  component.put("IS_INTEGRATED", productDetails.getBoolean("IS_INTEGRATED"));
                  component.put("SERVER_STATUS", productLicenseDetails.getBoolean("RUNNING_STATUS") ? "up" : "down");
                  component.put("DISPLAY_NAME", productDetails.optString("DISPLAY_NAME", null));
                  component.put("TAG_NAME", productDetails.optString("TAG_NAME", null));
                  component.put("ICON_STYLE", productDetails.optString("ICON_STYLE", productDetails.optString("TAG_NAME", null)));
                  component.put("PRODUCT_ID", productDetails.optString("PRODUCT_ID", null));
                  component.put("COMPONENT_NAME", componentName);
                  licenseStatus.put(component);
               } catch (Exception var25) {
                  out.log(Level.INFO, "", (Throwable)var25);
               }
            } else if (productDetails.has("IS_PRIMARY_PRODUCT") && productDetails.getBoolean("IS_PRIMARY_PRODUCT")) {
               try {
                  Long productId = productDetails.getLong("PRODUCT_ID");
                  String downloadUrl = rb.getString(CommonUtil.getDownloadUrl(productId));
                  productDetails.put("DOWNLOAD_LINK", downloadUrl);
                  productDetails.put("CAN_RENDER", true);
                  nonIntegratedPrimaryProduct.put(productDetails);
               } catch (Exception var24) {
                  out.log(Level.INFO, "", (Throwable)var24);
               }
            }
         }

         status.put("LICENSE_DETAILS", licenseStatus);
         status.put("PROMOTION_COMPONENTS", LicensePromotionHandler.getComplementaryComponents(licenseComponentDetails));
         status.put("NON_INTEGRATED_PRIMARY_PRODUCT", nonIntegratedPrimaryProduct);
      } catch (Exception var26) {
         out.log(Level.INFO, "", (Throwable)var26);
      }

      return status;
   }

   public static JSONArray getComponentNames(JSONArray message, boolean isBDLicense) {
      try {
         if (message != null) {
            List<Long> list = new ArrayList<>();
            JSONArray ComponentNames = new JSONArray();

            for (int i = 0; i < message.length(); i++) {
               list.add(message.getLong(i));
            }

            list = isBDLicense ? LicensePromotionHandler.getPurchasedProductIDs(list) : list;
            Collections.sort(list);

            for (Long productId : list) {
               JSONObject productDetails = CommonUtil.getADSProductDetails("PRODUCT_ID", productId.toString());
               String displayName = productDetails.optString("DISPLAY_NAME", null);
               ComponentNames.put(displayName);
            }

            return ComponentNames;
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return null;
   }

   public static String messageConvertion(ADSResourceBundle rb, JSONArray message, boolean isBDLicense) {
      try {
         if (message != null) {
            List<Long> list = new ArrayList<>();
            StringBuilder finalMessage = new StringBuilder();

            for (int i = 0; i < message.length(); i++) {
               list.add(message.getLong(i));
            }

            list = isBDLicense ? LicensePromotionHandler.getPurchasedProductIDs(list) : list;
            Collections.sort(list);
            int length = list.size() - 1;

            for (Long productId : list) {
               JSONObject productDetails = CommonUtil.getADSProductDetails("PRODUCT_ID", productId.toString());
               String displayName = productDetails.optString("DISPLAY_NAME", null);
               if (length == 1) {
                  finalMessage.append(displayName).append(" ").append(rb.getString("ads.common.text.and")).append(" ");
               } else if (length != 0) {
                  finalMessage.append(displayName).append(", ");
               } else {
                  finalMessage.append(displayName).append(".");
               }

               length--;
            }

            return finalMessage.toString();
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return null;
   }

   public static JSONArray errorHandling(JSONArray exception, ADSResourceBundle rb, boolean isBDLicense) {
      JSONArray errMsg = new JSONArray();

      try {
         List<Long> list = new ArrayList<>();
         JSONObject exceptionalComponents = new JSONObject();

         for (int i = 0; i < exception.length(); i++) {
            JSONObject err = exception.getJSONObject(i);
            Iterator iter = err.keys();

            while (iter.hasNext()) {
               String productId = (String)iter.next();
               list.add(Long.valueOf(productId));
               exceptionalComponents.put(productId, err.get(productId));
            }
         }

         list = isBDLicense ? LicensePromotionHandler.getPurchasedProductIDs(list) : list;
         Collections.sort(list);

         for (Long productId : list) {
            JSONObject productDetails = CommonUtil.getADSProductDetails("PRODUCT_ID", productId.toString());
            String displayName = productDetails.optString("DISPLAY_NAME", null);
            if (!errMsg.toString().contains(displayName)) {
               errMsg.put(new JSONObject().put(displayName, rb.getString(exceptionalComponents.optString(productId.toString(), new JSONObject().toString()))));
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return errMsg;
   }

   public static JSONArray getPurchasedComponentNames(String licenseFileDir) {
      try {
         LicenseXMLParser xmlParser = new LicenseXMLParser(licenseFileDir);
         return xmlParser.getAllComponentNames();
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
         return null;
      }
   }

   public static JSONObject getLicenseRawDetails(Long productId) throws Exception {
      JSONObject licenseDetails = null;
      if (CommonUtil.getProductId() == productId) {
         licenseDetails = LicenseManager.getLicenseDetails();
      } else {
         RestAPI api = new RestAPI();
         Properties params = new Properties();
         api.execute(RestAPIUtil.getAPIId(productId, "GET_HOST_LICENSE_DETAILS"), params);
         licenseDetails = api.getResponseJSON().getJSONObject("LICENSE_RAWDATA");
      }

      return licenseDetails;
   }

   public static JSONObject getModuleLicenseDetails(Long productId, String moduleName) {
      JSONObject productJSON = new JSONObject();

      try {
         if (CommonUtil.isProductIntegrated(productId) && RestAPIUtil.checkApiExists(productId, "IS_MODULE_LICENSED")) {
            RestAPI restApi = new RestAPI();
            Properties requestPrams = new Properties();
            requestPrams.put("LICENSE_MODULE", moduleName);
            restApi.execute(productId, "IS_MODULE_LICENSED", requestPrams);
            String responseText = restApi.getResponseText();
            JSONObject responseData = new JSONObject(responseText);
            if (responseData.length() == 0) {
               productJSON.put("LIC_WAR_MSG", "ads.restapi.error.no_response");
               return productJSON;
            }

            Iterator responseIterator = responseData.keys();

            while (responseIterator.hasNext()) {
               String responseParamName = (String)responseIterator.next();
               if ("IS_LICENSED".equalsIgnoreCase(responseParamName)) {
                  productJSON.put(responseParamName, responseData.getBoolean(responseParamName));
               } else {
                  productJSON.put(responseParamName, responseData.optString(responseParamName, null));
               }
            }
         } else {
            productJSON.put("IS_LICENSED", true);
         }
      } catch (Exception var9) {
         productJSON.put("IS_LICENSED", false);
         productJSON.put("LIC_ERROR_MSG", "ads.restapi.error.api_not_found_description");
         out.log(Level.INFO, "Exception in LicenseHandler.getModuleLicenseDetails()" + var9.getMessage());
      }

      return productJSON;
   }

   static {
      try {
         alternateComponents = new JSONObject();
         components = CommonUtil.getLicenseComponents();
         DataObject dO = CommonUtil.getPersistence().get("ADSSecondaryLicComponents", (Criteria)null);
         dO.sortRows("ADSSecondaryLicComponents", new SortColumn[]{new SortColumn(new Column("ADSSecondaryLicComponents", "PRIORITY_ID"), true)});
         Iterator i = dO.getRows("ADSSecondaryLicComponents");

         while (i.hasNext()) {
            Row r = (Row)i.next();
            Long productId = (Long)r.get("PRODUCT_ID");
            JSONObject productDetails = CommonUtil.getADSProductDetails("PRODUCT_ID", String.valueOf(productId));
            JSONObject secondaryProductDetails = CommonUtil.getADSProductDetails("PRODUCT_ID", String.valueOf(r.get("SECONDARY_COMPONENT_ID")));
            if (alternateComponents.has(productDetails.optString("COMPONENT_NAME", null))) {
               alternateComponents.getJSONArray(productDetails.optString("COMPONENT_NAME", null)).put(secondaryProductDetails.get("COMPONENT_NAME"));
            } else {
               alternateComponents.put(productDetails.optString("COMPONENT_NAME"), new JSONArray().put(secondaryProductDetails.get("COMPONENT_NAME")));
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "exception in static block" + var6.getMessage());
      }
   }
}
