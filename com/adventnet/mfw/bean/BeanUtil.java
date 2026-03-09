package com.adventnet.mfw.bean;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.AccessControl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.zoho.conf.Configuration;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class BeanUtil {
   private static final Logger OUT = Logger.getLogger(BeanUtil.class.getName());
   private static Map beanNameToObject = new ConcurrentHashMap(300);
   private static HashMap beanNameToDO = new HashMap();
   private static volatile AccessControl accessControl = null;

   public static void addBeans(DataObject beansDO) throws Exception {
      Iterator beanIterator = beansDO.getRows("Bean");
      List tableNames = beansDO.getTableNames();
      tableNames.remove("ConfFile");
      tableNames.remove("UVHValues");

      while (beanIterator.hasNext()) {
         Row beanRow = (Row)beanIterator.next();
         DataObject beanDO = beansDO.getDataObject(tableNames, beanRow);
         beanDO.sortRows("BeanInterceptor", new SortColumn[]{new SortColumn(new Column("BeanInterceptor", "ORDER_NO"), true)});
         String beanName = (String)beanRow.get(3);
         beanNameToDO.put(beanName, beanDO);
      }
   }

   public static Object lookup(String beanName) throws Exception {
      return lookup(beanName, null, 0);
   }

   public static Object lookup(String beanName, Object dist) throws Exception {
      return lookup(beanName, dist, 0);
   }

   public static Object lookup(String beanName, Object dist, int operation) throws Exception {
      if (dist == null && beanNameToObject.containsKey(beanName)) {
         return beanNameToObject.get(beanName);
      } else {
         DataObject beanDO = (DataObject)beanNameToDO.get(beanName);
         if (beanDO == null) {
            List personalityList = new ArrayList();
            personalityList.add("Bean");
            Criteria ct = new Criteria(Column.getColumn("Bean", "BEAN_NAME"), beanName, 0);
            SelectQuery beanSQ = QueryConstructor.getForPersonalities(personalityList, personalityList, ct);
            beanSQ.addSortColumn(new SortColumn(Column.getColumn("BeanInterceptor", "ORDER_NO"), true), 0);
            beanDO = DataAccess.get(beanSQ);
            if (beanDO.isEmpty()) {
               throw new RuntimeException("Bean Not found");
            }

            beanNameToDO.put(beanName, beanDO);
         }

         return getBeanProxy(beanName, beanDO, dist, operation);
      }
   }

   private static Object getBeanProxy(String beanName, DataObject beanDO, Object dist, int operation) throws Exception {
      OUT.log(Level.FINEST, "Bean and Interceptor DataObject for {0} is {1}", new Object[]{beanName, beanDO});
      String beanClassName = (String)beanDO.getFirstValue("Bean", 4);
      int txType = (Integer)beanDO.getFirstValue("Bean", 5);
      Class beanClass = Class.forName(beanClassName);
      Object beanObject = beanClass.newInstance();
      if (beanObject instanceof Initializable) {
         Initializable beanObj = (Initializable)beanObject;
         beanObj.initialize(beanDO);
         beanObject = beanObj;
      }

      ClassLoader cl = beanObject.getClass().getClassLoader();
      Class[] interfaces = beanObject.getClass().getInterfaces();
      Object beanProxy = null;
      if (txType == 0) {
         beanProxy = beanObject;
      } else {
         BeanProxy bp = createBeanProxy(dist);
         bp.setParams(beanObject, txType, dist, operation);
         beanProxy = Proxy.newProxyInstance(cl, interfaces, bp);
      }

      if (dist == null) {
         beanNameToObject.put(beanName, beanProxy);
      }

      return beanProxy;
   }

   private static BeanProxy createBeanProxy(Object dist) throws Exception {
      if (dist == null) {
         return new BeanProxy();
      } else {
         String className = Configuration.getString(BeanProxy.class.getName());
         return className == null ? new BeanProxy() : (BeanProxy)Class.forName(className).newInstance();
      }
   }

   public static int getTransactionType(String beanName) throws Exception {
      if (!beanNameToDO.containsKey(beanName)) {
         throw new IllegalArgumentException(
            "The given Bean is not initialized yet. Initialize the bean (or) call BeanUtil.lookUp(String) before invoking this api."
         );
      } else {
         DataObject beanDO = (DataObject)beanNameToDO.get(beanName);
         return (Integer)beanDO.getFirstValue("Bean", "TRANSACTION_TYPE");
      }
   }

   public static AccessControl getAccessControl() throws Exception {
      if (accessControl != null) {
         return accessControl;
      } else {
         String className = Configuration.getString(AccessControl.class.getName(), BeanUtil.DefaultAccessControl.class.getName());
         synchronized (BeanUtil.class) {
            if (accessControl == null) {
               accessControl = (AccessControl)Class.forName(className).newInstance();
            }
         }

         return accessControl;
      }
   }

   public static class DefaultAccessControl implements AccessControl {
      public boolean isResourceAllowed(long curUserId, long destId, Object resourceId, int operation) {
         return true;
      }
   }
}
