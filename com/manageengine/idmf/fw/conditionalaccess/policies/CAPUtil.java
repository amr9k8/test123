package com.manageengine.idmf.fw.conditionalaccess.policies;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CAPUtil {
   private static Logger logger = Logger.getLogger(CAPUtil.class.getName());
   private static ThreadLocal<ConditionalAccessRequestWrapper> parsedRequest = new ThreadLocal<>();
   private static ThreadLocal<Hashtable> userDetails = new ThreadLocal<>();

   public static ConditionalAccessRequestWrapper getParsedRequest() {
      if (parsedRequest.get() == null && IDMThreadLocal.getCurrentRequest() != null) {
         ConditionalAccessRequestWrapper requestWrapper = IDMAPIFactory.getInstance()
            .getCAPDataProvider()
            .getRequestWrapper(IDMThreadLocal.getCurrentRequest());
         if (requestWrapper != null) {
            parsedRequest.set(requestWrapper);
         } else {
            parsedRequest.set(new ConditionalAccessRequestWrapper(IDMThreadLocal.getCurrentRequest()));
         }
      }

      return parsedRequest.get();
   }

   public static Hashtable getUserDetails() {
      if (userDetails.get() == null && IDMThreadLocal.getCurrentRequest() != null) {
         userDetails.set(IDMAPIFactory.getInstance().getCAPDataProvider().getAssociatedUserDetails(IDMThreadLocal.getCurrentRequest()));
      }

      return userDetails.get();
   }

   public static void clearThreadLocal() {
      parsedRequest.remove();
      userDetails.remove();
   }

   public static Object getInstance(String className, Class<?>[] argumentTypes, Object[] arguments) {
      try {
         return Class.forName(className).getConstructor(argumentTypes).newInstance(arguments);
      } catch (Exception var4) {
         logger.log(Level.WARNING, "Exception", (Throwable)var4);
         return null;
      }
   }

   public static Object getInstance(String className) {
      try {
         return getInstance(className, null, null);
      } catch (Exception var2) {
         logger.log(Level.WARNING, "Exception", (Throwable)var2);
         return null;
      }
   }

   public static boolean isLoopBackAddress() {
      try {
         return InetAddress.getByName(IDMThreadLocal.getCurrentRequest().getRemoteAddr()).isLoopbackAddress();
      } catch (UnknownHostException var1) {
         logger.log(Level.WARNING, "Exception", (Throwable)var1);
         return false;
      }
   }

   public static boolean isCondtionalAccessEnabled() {
      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("IDMFConditionalAccessPolicies"));
         Criteria enabledPolicyCrit = new Criteria(Column.getColumn("IDMFConditionalAccessPolicies", "IS_ENABLED"), true, 0);
         Join featureIdJoin = new Join(
            "IDMFConditionalAccessPolicies", "IDMFConditionalAccessPoliciesVsFeatures", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2
         );
         Criteria featureEnableCrit = new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFeatures", "IS_ENABLED"), true, 0);
         selectQuery.setCriteria(enabledPolicyCrit.and(featureEnableCrit));
         selectQuery.addJoin(featureIdJoin);
         return DBUtilHandler.getTotalCount(selectQuery) > 0L;
      } catch (Exception var4) {
         var4.printStackTrace();
         return false;
      }
   }
}
