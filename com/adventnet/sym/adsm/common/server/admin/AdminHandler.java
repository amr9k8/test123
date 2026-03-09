package com.adventnet.sym.adsm.common.server.admin;

import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.ConnectionHandler;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class AdminHandler {
   public static final String HOST = "HOST";
   public static final String PORT = "PORT";
   public static final String PROTOCOL = "PROTOCOL";
   public static final String CONTEXT = "CONTEXT";
   private static Logger logger = Logger.getLogger(AdminHandler.class.getName());

   public static Properties getAddOnRow(String productName) throws Exception {
      Properties p = null;

      try {
         JSONObject integratedProducts = JumpToHandler.getProductSettings(productName);
         Iterator it = integratedProducts.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            JSONObject settings = integratedProducts.getJSONObject(key);
            if (settings.has("IS_INTEGRATED")) {
               p = new Properties();
               p.put("HOST", settings.optString("HOST", null));
               p.put("PORT", (Integer)settings.get("PORT"));
               p.put("PROTOCOL", settings.optString("PROTOCOL", null));
               p.put("productName", settings.optString("PRODUCT_NAME", null));
               p.put("CONTEXT", settings.optString("CONTEXT", null));
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return p;
   }

   public static ArrayList getAddOnList(ArrayList productList) {
      ArrayList<Properties> list = new ArrayList<>();

      try {
         JSONObject integratedProducts = JumpToHandler.getProductSettingsWOP();
         Iterator it = integratedProducts.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            JSONObject settings = integratedProducts.getJSONObject(key);
            if (settings.has("IS_INTEGRATED")) {
               String productName = settings.optString("PRODUCT_NAME", null);
               if (productList.contains(productName)) {
                  Properties p = new Properties();
                  p.put("HOST", settings.optString("HOST", null));
                  p.put("PORT", (Integer)settings.get("PORT"));
                  p.put("PROTOCOL", settings.optString("PROTOCOL", null));
                  p.put("productName", productName);
                  list.add(p);
               }
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return list;
   }

   public static boolean deleteAddOnRow(String pdtName) {
      boolean deleted = false;

      try {
         if (!pdtName.equalsIgnoreCase("ManageEngine ServiceDesk Plus")) {
            JumpToHandler.removeSettings(pdtName);
         }

         deleted = true;
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return deleted;
   }

   public static boolean addProductDetails(String productName, Properties prop) throws Exception {
      boolean status = false;

      try {
         Long productId = productName != null ? CommonUtil.getProductId(productName) : null;
         if (productId != null) {
            JSONObject productSettings = new JSONObject();
            productSettings.put("PRODUCT_ID", productId);
            productSettings.put("PROTOCOL", prop.getProperty("PROTOCOL"));
            String prodprotocol = prop.getProperty("PROTOCOL");
            if (productName.equalsIgnoreCase("ManageEngine ADSelfService Plus") && prodprotocol.equalsIgnoreCase("http")) {
               AgentSchedulerHandler.setMachineLogonTFA(false, false);
            }

            productSettings.put("HOST", prop.getProperty("HOST"));
            productSettings.put("PORT", (Integer)prop.get("PORT"));
            if (prop.get("CONTEXT") != null) {
               productSettings.put("CONTEXT", prop.get("CONTEXT"));
            }

            productSettings.put("INTEGRATED_PRODUCT_NAME", CommonUtil.getProductName());
            Boolean isAccessUrl = (Boolean)(prop.containsKey("IS_ACCESS_URL") ? prop.get("IS_ACCESS_URL") : false);
            if ("ManageEngine ADSelfService Plus".equalsIgnoreCase(productName) || JumpToHandler.testConnection(productSettings, false)) {
               if (productName.equalsIgnoreCase("ManageEngine ServiceDesk Plus")) {
                  if (!prop.getProperty("TECHNICIAN_KEY").equalsIgnoreCase("") && !testSDPConnection(productSettings, prop.getProperty("TECHNICIAN_KEY"))) {
                     status = false;
                  } else {
                     JumpToHandler.removeSettings(productName);
                     if (prop.getProperty("HOST_PARAM") != null) {
                        productSettings.put("HOST", prop.getProperty("HOST_PARAM"));
                     }

                     logger.log(Level.INFO, "Before addSettings - productSettings:" + productSettings.toString());
                     JumpToHandler.addSettings(productSettings);
                     if (!prop.getProperty("TECHNICIAN_KEY").equalsIgnoreCase("")) {
                        CommonUtil.setProductParamValue(productId.toString(), "TECHNICIAN_KEY", prop.getProperty("TECHNICIAN_KEY"));
                     }

                     status = true;
                  }
               } else {
                  JSONObject versionDetails = new JSONObject();

                  try {
                     if (!isAccessUrl) {
                        StringBuilder url = new StringBuilder(productSettings.optString("PROTOCOL", null))
                           .append("://")
                           .append(productSettings.optString("HOST", null))
                           .append(":")
                           .append(productSettings.optString("PORT", null))
                           .append(productSettings.optString("CONTEXT") + "/servlet/GetProductVersion");
                        versionDetails = new JSONObject(RestAPIUtil.getConnectionResult(url.toString(), ""));
                     }
                  } catch (Exception var9) {
                     var9.printStackTrace();
                  }

                  if (isAccessUrl || versionDetails.has("PRODUCT_NAME") && versionDetails.optString("PRODUCT_NAME", null).equalsIgnoreCase(productName)) {
                     if (prop.getProperty("HOST_PARAM") != null) {
                        productSettings.put("HOST", prop.getProperty("HOST_PARAM"));
                     }

                     logger.log(Level.INFO, "Before updateSettings - productSettings:" + productSettings.toString());
                     JumpToHandler.updateSettings(productSettings);
                     com.adventnet.sym.adsm.common.server.util.CommonUtil.generateQrForSettingsConfiguration();
                     status = true;
                  }
               }
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
         if (var10.getMessage().toLowerCase().contains("key_not_found")) {
            throw new Exception(var10.getMessage());
         }

         if (var10.getMessage().toLowerCase().contains("access_denied")) {
            throw new Exception(var10.getMessage());
         }
      }

      return status;
   }

   public static boolean testSDPConnection(JSONObject productSettings, String technicianKey) throws Exception {
      try {
         Properties prop = new Properties();
         String url = CommonUtil.constructURL(productSettings).toString();
         prop.setProperty("URLSTRING", url);
         prop.setProperty("TECHNICIAN_KEY", technicianKey);
         prop.setProperty("REQUEST_METHOD", "GET");
         prop.setProperty(
            "mailText",
            "{\r\n    \"operation\": {\r\n        \"details\": {\r\n            \"from\": \"0\",\r\n            \"limit\": \"1\",\r\n            \"filterby\": \"All_Requests\"\r\n        }\r\n    }\r\n}"
         );
         Properties resultProp = ConnectionHandler.callSDPAPI(prop);
         logger.log(Level.INFO, prop.toString());
         if (resultProp.getProperty("MESSAGE").equalsIgnoreCase("failed") && resultProp.getProperty("MESSAGE").equals("")) {
            return false;
         } else {
            String status = resultProp.getProperty("STATUS");
            if (status.equalsIgnoreCase("success")) {
               String result = resultProp.getProperty("MESSAGE");
               JSONObject jsonResult = new JSONObject(result);
               jsonResult = jsonResult.getJSONObject("operation").getJSONObject("result");
               if (jsonResult.optString("status", null).equalsIgnoreCase("success")) {
                  return true;
               } else {
                  throw new Exception(jsonResult.optString("message", null));
               }
            } else {
               return false;
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
         if (var8.getMessage().toLowerCase().contains("authentication failed")) {
            throw new Exception("adssp.admin.connection.api_key_not_found");
         } else if (var8.getMessage().contains("Technician does not have permissions to view requests")) {
            throw new Exception("adssp.admin.connection.api_key_access_denied");
         } else {
            return false;
         }
      }
   }

   public static String getAccessURL() {
      return AccessURLHandler.getAccessURL();
   }

   public static String getProductAccessUrl() {
      return AccessURLHandler.getCustomAccessUrl();
   }
}
