package com.adventnet.sym.adsm.common.server.dbsync;

import com.manageengine.ads.fw.dbsync.ExecutorImpl;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class SSPExecutorImpl extends ExecutorImpl {
   private static Logger out = Logger.getLogger("ADSDBSyncLogger");

   public String execute(JSONObject jsonRow) {
      String result = "success";

      try {
         String moduleName = jsonRow.optString("MODULE_NAME", null);
         if (!moduleName.equals("DomainConfiguration")) {
            if (moduleName.equals("ProductSync") && !jsonRow.optString("PUBLISHER_PRODUCT_TAG_NAME").equalsIgnoreCase("AD360")) {
               out.log(Level.INFO, "ProductSync has been skipped for publisher product :: " + jsonRow.optString("PUBLISHER_PRODUCT_TAG_NAME"));
               return result;
            }

            return super.execute(jsonRow);
         }

         Properties domainProperties = this.getDomainDetails(jsonRow);
         String domainName = domainProperties.getProperty("DomainName");
         String userName = domainProperties.getProperty("UserName");
         String password = domainProperties.getProperty("Password");
         JSONObject domainDetails = DomainHandler.getDomainDetails(domainName);
         if (domainDetails.length() != 0) {
            domainName = domainDetails.optString("DOMAIN_NAME", null);
            String oldUserName = domainDetails.has("USER_NAME") ? domainDetails.optString("USER_NAME", null) : null;
            if (userName == null || oldUserName != null && !oldUserName.equals("") && !userName.equalsIgnoreCase(oldUserName)) {
               userName = domainDetails.optString("USER_NAME", null);
               password = domainDetails.optString("PASSWORD", null);
            }
         }

         int operation = jsonRow.getInt("OPERATION");
         if (operation == 1 || operation == 2) {
            String authenticationRequired = domainProperties.getProperty("IsAuthRequired");
            String isDefaultDomain = domainProperties.getProperty("IsDefaultDomain");
            String[] dcs = domainProperties.getProperty("DCList").split(",");
            ArrayList<String> dcList = new ArrayList<>(Arrays.asList(dcs));
            Properties prop = new Properties();
            prop.put("IS_AUTHENTICATION_REQUIRED", "false");
            prop.put("DOMAIN_NAME", domainName);
            if (domainDetails.has("DOMAIN_DISPLAY_NAME")) {
               prop.put("DOMAIN_DISPLAY_NAME", domainDetails.optString("DOMAIN_DISPLAY_NAME", null));
            }

            if (authenticationRequired != null && authenticationRequired.equalsIgnoreCase("true")) {
               prop.put("USER_DISTINGUISHED_NAME", userName);
               prop.put("PASSWORD", password);
               prop.put("IS_AUTHENTICATION_REQUIRED", authenticationRequired);
            }

            prop.put("DOMAIN_CONTROLLER_LIST", dcList);
            if (isDefaultDomain != null && isDefaultDomain.equalsIgnoreCase("true")) {
               prop.put("IS_DEFAULT_DOMAIN", "true");
            } else {
               String defaultDomain = DomainHandler.getDefaultDomain();
               if (!defaultDomain.equalsIgnoreCase("") && !defaultDomain.equalsIgnoreCase(domainName)) {
                  prop.put("IS_DEFAULT_DOMAIN", "false");
               } else {
                  prop.put("IS_DEFAULT_DOMAIN", "true");
               }
            }

            if (operation == 1) {
               if (!DomainHandler.isDomainExists()) {
                  prop.put("IS_DEFAULT_DOMAIN", "true");
               } else {
                  prop.put("IS_DEFAULT_DOMAIN", "false");
               }

               DomainHandler.addDomainDetails(prop, new boolean[]{!CommonUtil.isProductIntegrated()});
            } else if (authenticationRequired == null && prop.getProperty("IS_DEFAULT_DOMAIN").equalsIgnoreCase("true")) {
               DomainHandler.setDefaultDomain(domainName, new boolean[]{true});
            } else if (authenticationRequired != null) {
               DomainHandler.updateDomainDetails(prop, new boolean[]{!CommonUtil.isProductIntegrated()});
            }
         }
      } catch (Exception var16) {
         result = var16.getMessage() != null ? var16.getMessage() : var16.toString();
         out.log(Level.INFO, "Unable to Execute Row - Reason : " + result);
      }

      return result;
   }

   private Properties getDomainDetails(JSONObject row) throws Exception {
      Properties properties = new Properties();
      JSONArray columns = row.getJSONArray("COLUMNS");

      for (int i = 0; i < columns.length(); i++) {
         JSONObject column = columns.getJSONObject(i);
         properties.put(column.optString("NAME", null), column.optString("VALUE", null));
      }

      return properties;
   }
}
