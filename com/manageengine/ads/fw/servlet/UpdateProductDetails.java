package com.manageengine.ads.fw.servlet;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPIConstants;
import com.manageengine.ads.fw.authentication.ADSProductAuthenticator;
import com.manageengine.ads.fw.authorization.authtoken.ADSAuthTokenHandler;
import com.manageengine.ads.fw.dbsync.DBSyncLogHandler;
import com.manageengine.ads.fw.dbsync.DBSyncModulesContainer;
import com.manageengine.ads.fw.integration.IntegrationChangeListener;
import com.manageengine.ads.fw.integration.ProductActivationHandler;
import com.manageengine.ads.fw.security.SecurityManager;
import com.manageengine.ads.fw.ssl.HostVerifier;
import com.manageengine.ads.fw.ssl.TrustStoreUtil;
import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ProductAccessHostHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class UpdateProductDetails extends HttpServlet implements RestAPIConstants {
   protected static Logger out = Logger.getLogger("ADSLogger");

   public void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      String responseText = "Failed";
      IntegrationChangeListener integChangeLis = null;

      try {
         String className = CommonUtil.getProductParamValue("INTEGRATION_CHANGE_LISTENER_IMPL");
         if (className != null) {
            Class<?> cc = Class.forName(className);
            integChangeLis = (IntegrationChangeListener)cc.newInstance();
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      try {
         String productName = request.getParameter("INTEGRATED_PRODUCT_NAME");
         String updateType = request.getParameter("UPDATE_TYPE");
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0);
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSProductDetails");
         boolean[] isLeftJoins = new boolean[tableList.size()];
         Arrays.fill(isLeftJoins, true);
         DataObject dO = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, isLeftJoins, c));
         if (!dO.isEmpty()) {
            Row row = dO.getRow("ADSProducts");
            Long productId = (Long)row.get("PRODUCT_ID");
            ADSAuthTokenHandler.removeAllTokens(productId, null);

            try {
               isUserAuthenticated(request);
            } catch (Exception var20) {
               responseText = new JSONObject(var20.getMessage()).optString("ERROR_CODE", null);
               throw var20;
            }

            if (updateType.equalsIgnoreCase("remove")) {
               this.removeProductIntegration(productName);
               if (integChangeLis != null) {
                  integChangeLis.postRemove();
               }
            } else {
               if (integChangeLis != null) {
                  integChangeLis.preUpdate();
               }

               String protocol = request.getParameter("PROTOCOL");
               String host = this.getReachableHostName(request);
               int port = Integer.parseInt(request.getParameter("PORT"));
               String context = request.getParameter("CONTEXT");
               if (request.getParameter("PRODUCT_ACTIVATION_DETAILS") != null) {
                  JSONArray productActivationDetails = new JSONArray(request.getParameter("PRODUCT_ACTIVATION_DETAILS"));
                  ProductActivationHandler.updateProductActivationDetails(productActivationDetails);
               }

               TrustStoreUtil.trustProductURL(CommonUtil.constructURL(protocol, host, port, context).toString());
               row = !dO.containsTable("ADSProductDetails") ? new Row("ADSProductDetails") : dO.getRow("ADSProductDetails");
               row.set("PRODUCT_ID", productId);

               for (String col : row.getColumns()) {
                  if (request.getParameter(col) != null && !col.equalsIgnoreCase("USERNAME") && !col.equalsIgnoreCase("PASSWORD")) {
                     row.set(col, MetaDataUtil.convert(request.getParameter(col), row.getColumnType(col)));
                  }
               }

               row.set("HOST", host);
               row.set("IS_REMOTELY_HOSTED", !CommonUtil.isSameHost(host));
               if (!dO.containsTable("ADSProductDetails")) {
                  dO.addRow(row);
               } else {
                  dO.updateRow(row);
               }

               CommonUtil.getPersistence().update(dO);
               request.getSession().getServletContext().setAttribute("IS_PRODUCT_INTEGRATED", true);
               String canResetLogs = request.getParameter("RESET_DB_SYNC_LOG");
               if (canResetLogs == null) {
                  DBSyncLogHandler.resetLog();
               }

               new UpdateProductDetails.ExistingDataPublisher(productId).start();
               if (request.getParameter("PARENT_APP") != null) {
                  CommonUtil.setProductParamValue(String.valueOf(CommonUtil.getProductId()), "PARENT_JUMPTO_URL", request.getParameter("PARENT_JUMPTO_URL"));
                  if (request.getParameter("PARENT_ACTIVATION_URL") != null) {
                     CommonUtil.setProductParamValue(
                        String.valueOf(CommonUtil.getProductId()), "PARENT_ACTIVATION_URL", request.getParameter("PARENT_ACTIVATION_URL")
                     );
                  }

                  CommonUtil.setProductParamValue(String.valueOf(CommonUtil.getProductId()), "PARENT_APP", request.getParameter("PARENT_APP"));
                  String parentAppName = request.getParameter("PARENT_APP");
                  CommonUtil.setParentProductId(CommonUtil.getProductId(parentAppName));
               }

               if (request.getParameter("PARENT_APP_SEQNO") != null) {
                  CommonUtil.setProductParamValue(String.valueOf(CommonUtil.getProductId()), "PARENT_APP_SEQNO", request.getParameter("PARENT_APP_SEQNO"));
               }

               if (request.getParameter("PARENT_APP_LOCALE") != null) {
                  CommonUtil.setProductParamValue(String.valueOf(CommonUtil.getProductId()), "PARENT_APP_LOCALE", request.getParameter("PARENT_APP_LOCALE"));
               }

               String eventIndex = request.getParameter("EVENT_INDEX");
               DBSyncModulesContainer.storeSubscriptionDetails(productId.toString(), eventIndex == null ? "0" : eventIndex);
               StartupUtil.addParentProduct(CommonUtil.getProductTagName(CommonUtil.getProductId(productName)));
               if (integChangeLis != null) {
                  integChangeLis.postUpdate();
               }
            }

            SecurityManager.resetAllowedDomainValues();
            CommonUtil.storeProductDetails();
            responseText = "Success";
         }
      } catch (Exception var22) {
         out.log(Level.INFO, "Exception in UpdateProductDetails:", (Throwable)var22);
      }

      CommonUtil.setResponseText(response, responseText);
   }

   private static void isUserAuthenticated(HttpServletRequest request) throws Exception {
      String userName = request.getParameter("USERNAME");
      String domainName = CommonUtil.getApplicationDomainName();
      if (request.getParameter("isProductUser") != null && !Boolean.parseBoolean(request.getParameter("isProductUser"))) {
         domainName = request.getParameter("domainName");
      }

      String host = request.getParameter("HOST");
      String clientHost = request.getRemoteAddr();
      String authenticatorClass = CommonUtil.getProductParamValue("PRODUCT_AUTHENTICATION_CLASS");
      ADSProductAuthenticator authenticator = authenticatorClass == null
         ? new ADSProductAuthenticator()
         : (ADSProductAuthenticator)Class.forName(authenticatorClass).newInstance();
      if (userName != null && !userName.equalsIgnoreCase("")) {
         String password = request.getParameter("PASSWORD");
         if (!authenticator.isSuperAdmin(userName, password, domainName, false)) {
            throw new Exception(ADSErrorHandler.getErrorObject("00004000").toString());
         }
      } else {
         throw new Exception(ADSErrorHandler.getErrorObject("00007").toString());
      }
   }

   public void removeProductIntegration(String productName) throws Exception {
      Long productId = CommonUtil.getProductId(productName);
      ArrayList<Long> productIds = CommonUtil.getIntegratedProductDetailsID(productName);
      DBSyncModulesContainer.resetSubscription(productIds);
      DBSyncModulesContainer.resetDistribution(productIds);
      Criteria cri = new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), productId, 0);
      cri = cri.or(new Criteria(Column.getColumn("ADSProductDetails", "INTEGRATED_PRODUCT_NAME"), productName, 0));
      CommonUtil.getPersistence().delete(cri);
      StartupUtil.removeParentProduct(CommonUtil.getProductTagName(CommonUtil.getProductId(productName)));
      ProductAccessHostHandler.deleteProductHosts(null);
   }

   public String getReachableHostName(HttpServletRequest request) throws Exception {
      String protocol = request.getParameter("PROTOCOL");
      String host = request.getParameter("HOST");
      int port = Integer.parseInt(request.getParameter("PORT"));
      String context = request.getParameter("CONTEXT");

      try {
         String hostNames = request.getParameter("HOST_NAMES");
         if (hostNames != null) {
            return HostVerifier.getReachableHostName(protocol, host, port, context, new JSONArray(hostNames));
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Unable to get reachable host name from HOST_NAMES", var7.getMessage());
      }

      return host;
   }

   private static class ExistingDataPublisher extends Thread {
      private Long productId;

      public ExistingDataPublisher(Long productId) {
         this.productId = productId;
      }

      @Override
      public void run() {
         UpdateProductDetails.out.log(Level.INFO, "Started publishing existing events");

         try {
            DBSyncModulesContainer.publishExistingData(this.productId, true);
         } catch (Exception var2) {
            UpdateProductDetails.out.log(Level.INFO, "Problem in UpdateProductDetails:ExistingDataPublisher:run():" + var2.getMessage());
         }

         UpdateProductDetails.out.log(Level.INFO, "Completed publishing existing data");
      }
   }
}
