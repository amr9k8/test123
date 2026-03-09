package com.adventnet.customview;

import com.adventnet.customview.service.ServiceProvider;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.mfw.bean.Initializable;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CustomViewManagerImpl implements Serializable, CustomViewManager, Initializable {
   private static int instanceIdCounter = 0;
   private int instanceId;
   private static byte[] lockObj = new byte[0];
   Persistence persistence;
   private static final Logger OUT = Logger.getLogger(CustomViewManagerImpl.class.getName());
   protected ServiceProvider serviceProviderToInvoke = null;
   protected CustomViewManagerContext customViewManagerContext = null;
   protected List spList = new ArrayList();

   public CustomViewManagerImpl() {
      synchronized (lockObj) {
         this.instanceId = instanceIdCounter++;
      }

      try {
         this.persistence = (Persistence)BeanUtil.lookup("Persistence");
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public void initialize(DataObject dobj) throws CustomViewException {
      try {
         Iterator properties = dobj.get("BeanProperties", "PROPERTY");
         Iterator values = dobj.get("BeanProperties", "VALUE");
         HashMap propertyMap = new HashMap();

         while (properties.hasNext() && values.hasNext()) {
            propertyMap.put(properties.next(), values.next());
         }

         String customViewType = (String)propertyMap.get("CustomViewType");
         int communicationMode = Integer.parseInt((String)propertyMap.get("CommunicationMode"));
         OUT.log(Level.FINER, " CVMgr[{0}] Getting cvSPs....", new Integer(this.instanceId));
         SelectQuery sqForGet = getSelectQueryForCVSPs(customViewType, new Integer(communicationMode));
         OUT.log(Level.FINER, " sqForGet : {0}", sqForGet);
         DataObject cvServiceProvidersDO = this.persistence.get(sqForGet);
         OUT.log(Level.FINER, " cvServiceProvidersDO : {0}", cvServiceProvidersDO);
         String coreClientService = getCoreServiceProvider(cvServiceProvidersDO, "CLIENT");
         String coreServerService = getCoreServiceProvider(cvServiceProvidersDO, "SERVER");
         OUT.log(Level.FINER, " CORECLIENTSERVICE :{0}", coreClientService);
         OUT.log(Level.FINER, " CORESERVERSERVICE :{0}", coreServerService);
         ServiceProvider serverSP = (ServiceProvider)Thread.currentThread().getContextClassLoader().loadClass(coreServerService).newInstance();
         String[] serverServiceProviders = null;
         String[] clientServiceProviders = null;
         List clientList = getInterceptors(cvServiceProvidersDO, "Client");
         List serverList = getInterceptors(cvServiceProvidersDO, "Server");
         OUT.log(Level.FINER, " ClientServiceProviders  :{0}", clientList);
         OUT.log(Level.FINER, " ServerServiceProviders  :{0}", serverList);
         OUT.log(Level.FINER, " CVMgr[{0}] DONE with getting cvSPs.", new Integer(this.instanceId));
         if (serverServiceProviders != null) {
            serverList.addAll(Arrays.asList(serverServiceProviders));
         }

         if (clientServiceProviders != null) {
            clientList.addAll(Arrays.asList(clientServiceProviders));
         }

         clientList.add(coreClientService);
         OUT.log(Level.FINER, " CVMgr[{0}] serverList : {1}", new Object[]{new Integer(this.instanceId), serverList});
         OUT.log(Level.FINER, " CVMgr[{0}] clientList : {1}", new Object[]{new Integer(this.instanceId), clientList});
         serverServiceProviders = serverList.toArray(new String[serverList.size()]);
         clientServiceProviders = clientList.toArray(new String[clientList.size()]);
         this.customViewManagerContext = new CustomViewManagerContext(customViewType, communicationMode, this.instanceId, clientServiceProviders);
         this.serviceProviderToInvoke = this.getServiceProviderToInvoke(serverServiceProviders, serverSP, this.customViewManagerContext);
      } catch (Exception var16) {
         throw new CustomViewException(var16);
      }
   }

   private static SelectQuery getSelectQueryForCVSPs(String cvType, Integer mode) {
      SelectQuery sqForGet = new SelectQueryImpl(Table.getTable("CustomViewServiceProviders"));
      Criteria cvTypeCriteria = new Criteria(Column.getColumn("CustomViewServiceProviders", "CVTYPE"), cvType, 0, false);
      sqForGet.addSelectColumn(Column.getColumn("CustomViewServiceProviders", "*"));
      if (mode != null) {
         Criteria cvModeCriteria = new Criteria(Column.getColumn("ClientServiceProviders", "COMM_MODE"), mode, 0);
         Criteria nullCriteria = new Criteria(Column.getColumn("ClientServiceProviders", "COMM_MODE"), null, 0);
         cvModeCriteria = cvModeCriteria.or(nullCriteria);
         cvTypeCriteria = cvTypeCriteria.and(cvModeCriteria);
         cvModeCriteria = new Criteria(Column.getColumn("ServerServiceProviders", "COMM_MODE"), mode, 0);
         nullCriteria = new Criteria(Column.getColumn("ServerServiceProviders", "COMM_MODE"), null, 0);
         cvModeCriteria = cvModeCriteria.or(nullCriteria);
         cvTypeCriteria = cvTypeCriteria.and(cvModeCriteria);
      }

      String[] cvspToSP = new String[]{"CVTYPEID"};
      sqForGet.addJoin(new Join("CustomViewServiceProviders", "ClientServiceProviders", cvspToSP, cvspToSP, 1));
      sqForGet.addSelectColumn(Column.getColumn("ClientServiceProviders", "*"));
      sqForGet.addSortColumn(new SortColumn("ClientServiceProviders", "SPINDEX", true));
      sqForGet.addJoin(new Join("CustomViewServiceProviders", "ServerServiceProviders", cvspToSP, cvspToSP, 1));
      sqForGet.addSelectColumn(Column.getColumn("ServerServiceProviders", "*"));
      sqForGet.addSortColumn(new SortColumn("ServerServiceProviders", "SPINDEX", true));
      sqForGet.setCriteria(cvTypeCriteria);
      return sqForGet;
   }

   private static List getInterceptors(DataObject cvServiceProvidersDO, String vm) throws DataAccessException {
      OUT.log(Level.FINER, "\n\n getInterceptors for {0}", vm);
      Iterator rowIterator = cvServiceProvidersDO.getRows(vm + "ServiceProviders");
      List interceptors = new ArrayList();

      while (rowIterator.hasNext()) {
         Row interceptorsRow = (Row)rowIterator.next();
         interceptors.add(interceptorsRow.get("SERVICEPROVIDER"));
      }

      return interceptors;
   }

   private static String getCoreServiceProvider(DataObject cvServiceProvidersDO, String vm) throws DataAccessException {
      OUT.log(Level.FINER, "\n\n getCoreServiceProvider for {0}", vm);
      String colName = "CORE" + vm + "SERVICE";
      Row cvSPRow = cvServiceProvidersDO.getFirstRow("CustomViewServiceProviders");
      return (String)cvSPRow.get(colName);
   }

   private ServiceProvider getServiceProviderToInvoke(String[] serviceProviders, ServiceProvider lastServiceProvider, CustomViewManagerContext cvmContext) throws ClassNotFoundException, InstantiationException, IllegalAccessException {
      lastServiceProvider.setCustomViewManagerContext(cvmContext);
      this.spList.add(lastServiceProvider);
      int size = serviceProviders != null ? serviceProviders.length : 0;

      for (int i = size - 1; i > -1; i--) {
         OUT.log(Level.FINER, " CVMgr[{0}] serviceProviders.get({1})  : {2}", new Object[]{new Integer(this.instanceId), new Integer(i), serviceProviders[i]});
         ServiceProvider sp = (ServiceProvider)Thread.currentThread().getContextClassLoader().loadClass(serviceProviders[i]).newInstance();
         this.spList.add(sp);
         sp.setCustomViewManagerContext(cvmContext);
         sp.setNextServiceProvider(lastServiceProvider);
         lastServiceProvider = sp;
      }

      return lastServiceProvider;
   }

   @Override
   public ViewData getData(CustomViewRequest customViewRequest) throws CustomViewException {
      try {
         OUT.log(Level.FINER, " CVMImpl : Inside getData({0})", customViewRequest);
         SelectQuery sq = customViewRequest.getSelectQuery();
         if (sq == null) {
            OUT.finer(" CVMImpl : SelectQuery is null..checking out configuration");
            List listOfPers = new ArrayList();
            listOfPers.add("CustomViewConfiguration");
            listOfPers.add("SelectQuery");
            Criteria cvCondition = new Criteria(Column.getColumn("CustomViewConfiguration", "CVNAME"), customViewRequest.getCustomViewConfigurationName(), 0);
            DataObject customViewConfigurationDO = this.persistence.get(listOfPers, listOfPers, cvCondition);
            if (customViewConfigurationDO.isEmpty()) {
               throw new CustomViewException("No CustomViewConfiguration found for the given CVNAME : " + customViewRequest.getCustomViewConfigurationName());
            }

            customViewRequest.setCustomViewConfiguration(customViewConfigurationDO);
         }

         OUT.log(Level.FINER, " CVMImpl : Invoking {0} with cvRequest : {1}", new Object[]{this.serviceProviderToInvoke, customViewRequest});
         ViewData toReturn = this.serviceProviderToInvoke.process(customViewRequest);
         OUT.log(Level.FINER, " CVMImpl : returning viewData :{0}", toReturn);
         return toReturn;
      } catch (Exception var7) {
         OUT.throwing("CustomViewManagerImpl", "getData", var7);
         throw new CustomViewException(var7);
      }
   }

   @Override
   public CustomViewManagerContext getCustomViewManagerContext() {
      return this.customViewManagerContext;
   }
}
