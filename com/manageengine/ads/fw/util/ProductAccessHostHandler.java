package com.manageengine.ads.fw.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.dbsync.DBSyncModulesContainer;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.reverseproxy.ReverseProxyHandler;
import com.manageengine.ads.fw.security.SecurityManager;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ProductAccessHostHandler {
   public static Logger logger = Logger.getLogger("ADSLogger");
   private static final Long MAX_ACCESS_HOST_RETENTION_PERIOD = Long.valueOf(ObjectFactory.getServiceProperty("ads.products.access_host.retention", "1296000"));

   public static void addHost(Long productId, String host, Long lastUpdatedTime, boolean isCustomHost) throws DataAccessException {
      if (!isLocalHostOrLoopBackAddress(host)
         && (CommonUtil.isSameProduct(productId) || CommonUtil.isProductIntegrated(productId))
         && !containsHost(productId, host)) {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[]{true}).constructDataObject();
         dataObject.addRow(constructHostRow(productId, host, null, isCustomHost));
         CommonUtil.getPersistence(new boolean[]{true}).add(dataObject);
         resetProductHosts(productId);
      }
   }

   public static Row constructHostRow(Long productId, String host, Long lastUpdatedTime, boolean isCustomHost) {
      Row row = new Row("FwProductAccessHostDetails");
      row.set("PRODUCT_ID", productId);
      row.set("HOST_NAME", host.toLowerCase());
      row.set("LAST_USED_TIME", lastUpdatedTime == null ? System.currentTimeMillis() / 1000L : lastUpdatedTime);
      row.set("IS_CUSTOM", isCustomHost);
      return row;
   }

   private static void resetProductHosts(Long productID) {
      ReverseProxyHandler.updateProduct(productID.toString());
      SecurityManager.resetAllowedDomainValues();
   }

   public static void deleteHost(Long productId, String host) throws DataAccessException {
      if (containsHost(productId, host)) {
         Criteria deleteCriteria = new Criteria(Column.getColumn("FwProductAccessHostDetails", "PRODUCT_ID"), productId, 0)
            .and(new Criteria(Column.getColumn("FwProductAccessHostDetails", "HOST_NAME"), host.toLowerCase(), 0));
         CommonUtil.getPersistence(new boolean[]{true}).delete(deleteCriteria);
         resetProductHosts(productId);
      }
   }

   public static void deleteProductHosts(Long productId) throws Exception {
      DeleteQuery deleteQuery = new DeleteQueryImpl("FwProductAccessHostDetails");
      if (productId != null) {
         deleteQuery.setCriteria(new Criteria(Column.getColumn("FwProductAccessHostDetails", "PRODUCT_ID"), productId, 0));
      }

      CommonUtil.getPersistence(new boolean[]{true}).delete(deleteQuery);
      if (productId == null) {
         updateRealTimeProductHosts();
      }

      SecurityManager.resetAllowedDomainValues();
   }

   public static ArrayList<String> getAllHosts(Long productId) {
      ArrayList<String> hosts = new ArrayList<>();

      try {
         Iterator iterator = CommonUtil.getPersistence(new boolean[]{true})
            .get("FwProductAccessHostDetails", new Criteria(Column.getColumn("FwProductAccessHostDetails", "PRODUCT_ID"), productId, 0))
            .getRows("FwProductAccessHostDetails");
         if (iterator != null) {
            while (iterator.hasNext()) {
               String hostName = (String)((Row)iterator.next()).get("HOST_NAME");
               hosts.add(hostName);
            }
         }
      } catch (DataAccessException var4) {
         logger.log(Level.SEVERE, "Exception Occured while fetching Hosts ", (Throwable)var4);
      }

      return hosts;
   }

   public static boolean containsHost(Long productId, String host) throws DataAccessException {
      DataObject dataObject = CommonUtil.getPersistence(new boolean[]{true})
         .get(
            "FwProductAccessHostDetails",
            new Criteria(Column.getColumn("FwProductAccessHostDetails", "HOST_NAME"), host.toLowerCase(), 0)
               .and(new Criteria(Column.getColumn("FwProductAccessHostDetails", "PRODUCT_ID"), productId, 0))
         );
      return !dataObject.isEmpty() && dataObject.getRows("FwProductAccessHostDetails").hasNext();
   }

   public static void updateRealTimeProductHosts() throws Exception {
      String productHostName = CommonUtil.getProductHostName();
      Criteria expiredHostsCriteris = new Criteria(
            Column.getColumn("FwProductAccessHostDetails", "LAST_USED_TIME"), System.currentTimeMillis() / 1000L - MAX_ACCESS_HOST_RETENTION_PERIOD, 7
         )
         .and(new Criteria(Column.getColumn("FwProductAccessHostDetails", "PRODUCT_ID"), CommonUtil.getProductId(), 0));
      Criteria dynamicHostsCriteria = new Criteria(Column.getColumn("FwProductAccessHostDetails", "IS_CUSTOM"), false, 0)
         .and(new Criteria(Column.getColumn("FwProductAccessHostDetails", "PRODUCT_ID"), CommonUtil.getProductId(), 0));
      CommonUtil.getPersistence(new boolean[]{true}).delete(expiredHostsCriteris.or(dynamicHostsCriteria));
      if (HAHandler.isHAEnabled()) {
         productHostName = HAHandler.getVirtualHostName(CommonUtil.getProductName());
      }

      HashSet<String> hosts = ConnectionUtil.getAllHostName(productHostName);
      Long productId = CommonUtil.getProductId();

      for (String host : hosts) {
         addHost(productId, host, null, false);
      }
   }

   public static void updateHostUsageTime(Long productId, String requestHost, Long lastUsedTime) throws DataAccessException {
      Criteria hostCriteria = new Criteria(Column.getColumn("FwProductAccessHostDetails", "HOST_NAME"), requestHost.toLowerCase(), 0)
         .and(new Criteria(Column.getColumn("FwProductAccessHostDetails", "PRODUCT_ID"), productId, 0));
      DataObject dataObject = CommonUtil.getPersistence(new boolean[]{true}).get("FwProductAccessHostDetails", hostCriteria);
      if (!dataObject.isEmpty()) {
         Row hostRow = dataObject.getFirstRow("FwProductAccessHostDetails");
         hostRow.set("LAST_USED_TIME", lastUsedTime == null ? System.currentTimeMillis() / 1000L : lastUsedTime);
         dataObject.updateRow(hostRow);
         CommonUtil.getPersistence(new boolean[]{true}).update(dataObject);
      }
   }

   public static boolean isLocalHostOrLoopBackAddress(String hostName) {
      try {
         return "localhost".equalsIgnoreCase(hostName) || InetAddress.getByName(hostName).isLoopbackAddress();
      } catch (UnknownHostException var2) {
         return false;
      }
   }

   public static JSONArray syncProductHostDetails() {
      DBSyncModulesContainer.publishExistingData(new String[]{"FwProductAccessHostDetails"});
      return DBSynchronizer.syncWithSubscribers(new JSONObject());
   }
}
