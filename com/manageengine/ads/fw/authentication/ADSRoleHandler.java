package com.manageengine.ads.fw.authentication;

import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.Map.Entry;
import org.json.JSONObject;

public class ADSRoleHandler {
   public static HashMap getAAADetails(Long userId) {
      return getAAADetails(userId, null);
   }

   public static HashMap getAAADetails(Long userId, ADSResourceBundle rb) {
      HashMap aAAMap = new HashMap();
      aAAMap.put("AVAILABLE_TABS", getAvailableTabs(userId, rb));
      return aAAMap;
   }

   private static ArrayList getAvailableTabs(Long userId) {
      return getAvailableTabs(userId, null);
   }

   private static ArrayList getAvailableTabs(Long userId, ADSResourceBundle rb) {
      ArrayList<Map<String, Object>> tabList = new ArrayList<>();

      try {
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "USER_ID"), userId, 0);
         List<String> tableList = new ArrayList<>();
         tableList.add("AaaLogin");
         tableList.add("AaaAccount");
         tableList.add("AaaAuthorizedRole");
         tableList.add("AaaRole");
         tableList.add("ADSRoleVsTab");
         tableList.add("ADSTabs");
         DataObject dataObject = CommonUtil.getPersistence().get(tableList, c);
         TreeMap hashMap = new TreeMap();
         Iterator<Row> it = dataObject.getRows("ADSTabs");

         while (it.hasNext()) {
            Row tabRow = it.next();
            Map<String, Object> tabDetails = new HashMap<>();
            tabDetails.put("TAB_NAME", tabRow.get("TAB_NAME"));
            tabDetails.put("TAB_DISPLAY_NAME", rb == null ? tabRow.get("TAB_DISPLAY_NAME") : rb.getString((String)tabRow.get("TAB_DISPLAY_NAME")));
            tabDetails.put("TAB_URL", tabRow.get("TAB_URL"));
            Long priorityId = (Long)tabRow.get("PRIORITY");
            hashMap.put(priorityId, tabDetails);
         }

         for (Entry entry : hashMap.entrySet()) {
            tabList.add((Map<String, Object>)entry.getValue());
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return tabList;
   }

   public static Boolean isDefaultAdmin(Long userId) {
      try {
         ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         JSONObject data = dataProvider.getDefaultAdminCredentials();
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "USER_ID"), userId, 0)
            .and(new Criteria(Column.getColumn("AaaLogin", "NAME"), data.optString("ADMIN_USER_NAME", null), 0))
            .and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), data.optString("DOMAIN_NAME", null), 0));
         DataObject dO = CommonUtil.getPersistence().get("AaaLogin", c);
         return !dO.isEmpty();
      } catch (Exception var5) {
         var5.printStackTrace();
         return false;
      }
   }

   public static Boolean isAdminPwdChanged() {
      try {
         ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         JSONObject data = dataProvider.getDefaultAdminCredentials();
         DataObject accountDO = AuthDBUtil.getAccountPasswordDO(
            data.optString("ADMIN_USER_NAME", null), data.optString("SERVICE_NAME", null), data.optString("DOMAIN_NAME", null)
         );
         Row passRow = accountDO.getFirstRow("currentPass");
         String salt = (String)passRow.get("SALT");
         String algorithm = (String)passRow.get("ALGORITHM");
         String password = (String)passRow.get("PASSWORD");
         String adminPassword = AuthUtil.getEncryptedPassword(data.optString("DEFAULT_PASSWORD", null), salt, algorithm);
         if (!password.equals(adminPassword)) {
            return true;
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return false;
   }
}
