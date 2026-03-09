package com.adventnet.mfw.service;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.Starter;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.zoho.mickey.startup.MEServer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ServiceStarter {
   private static final Logger LOG = Logger.getLogger(ServiceStarter.class.getName());
   private static List serviceList = new ArrayList();
   public static HashMap serviceMap = new HashMap();
   private static List serviceDOList = new ArrayList();
   private static List createdServices = new ArrayList();
   private static List startedServices = new ArrayList();
   private static int sizeOfService = 7;
   private static Service webService = null;

   private ServiceStarter() {
   }

   public static void addServices(DataObject servicesDO) throws Exception {
      List tableNames = servicesDO.getTableNames();
      tableNames.remove("ConfFile");
      tableNames.remove("UVHValues");
      Iterator serviceIterator = servicesDO.getRows("Service");

      while (serviceIterator.hasNext()) {
         Row serviceRow = (Row)serviceIterator.next();
         DataObject serviceDO = servicesDO.getDataObject(tableNames, serviceRow);
         serviceDOList.add(serviceDO);
         String serviceName = (String)serviceRow.get(4);
         Service service = (Service)Class.forName((String)serviceRow.get(5)).newInstance();
         serviceList.add(serviceName);
         serviceMap.put(serviceName, service);
      }
   }

   public static void fetchServicesFromDB() throws Exception {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("Service"));
      sq.addSelectColumn(Column.getColumn("Service", "*"));
      sq.addSelectColumn(Column.getColumn("ServiceProperties", "*"));
      Join j1 = new Join("Service", "ServiceProperties", new String[]{"SERVICE_ID"}, new String[]{"SERVICE_ID"}, 1);
      Join j2 = new Join("Service", "Module", new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 1);
      sq.addJoin(j1);
      sq.addJoin(j2);
      sq.addSortColumn(new SortColumn(Column.getColumn("Module", "MODULEORDER"), true));
      sq.addSortColumn(new SortColumn(Column.getColumn("Service", "ORDER_ID"), true));
      DataObject services = DataAccess.get(sq);
      Iterator it = services.getRows("Service");
      sizeOfService = services.size("Service");

      while (it.hasNext()) {
         Row serviceRow = (Row)it.next();
         String serviceName = (String)serviceRow.get(4);
         DataObject serviceDO = (WritableDataObject)services.getDataObject(services.getTableNames(), serviceRow);
         Object service = null;

         try {
            service = Class.forName((String)serviceRow.get(5)).newInstance();
         } catch (Exception var10) {
            serviceList.clear();
            LOG.log(Level.SEVERE, "Exception occured while creating Service", (Throwable)var10);
            throw new Exception(var10);
         }

         serviceMap.put(serviceName, service);
         serviceDOList.add(serviceDO);
         serviceList.add(serviceName);
      }
   }

   private static void initSafeServices() throws Exception {
      ConsoleOut.println("");
      ConsoleOut.println("Creating WebService in SafeMode");
      webService = (Service)Class.forName("com.adventnet.mfw.service.WebService").newInstance();
      webService.create((DataObject)null);
      print("WebService", " CREATED ");
      ConsoleOut.println("");
      ConsoleOut.println("Starting WebService in SafeMode");
      webService.start();
      print("WebService", " STARTED ");
   }

   public static void initServices() throws Exception {
      if (Starter.isSafeStart()) {
         initSafeServices();
      } else {
         if (!PersistenceInitializer.onSAS()) {
            fetchServicesFromDB();
         }

         try {
            ConsoleOut.println("");
            ConsoleOut.println("Creating Services");
            ListIterator li = serviceList.listIterator(0);
            Iterator serviceDOIterator = serviceDOList.iterator();
            int progressRate = 25 / sizeOfService;

            int progress;
            for (progress = 60; li.hasNext(); progress += progressRate) {
               String serviceName = (String)li.next();
               Service service = (Service)serviceMap.get(serviceName);

               try {
                  DataObject serviceDO = (DataObject)serviceDOIterator.next();
                  service.create(serviceDO);
                  if (!Boolean.valueOf(PersistenceInitializer.getConfigurationValue("onSAS"))) {
                     ((MEServer)Starter.getNewServerClassInstance()).setSplashMessage("Initializing the " + serviceName + " ...", progress);
                  }

                  createdServices.add(serviceName);
                  LOG.log(Level.FINEST, "DataObject passed to create () is {0}", serviceDO);
                  print(serviceName, " CREATED ");
               } catch (Exception var12) {
                  print(serviceName, " FAILED ");
                  li.remove();
                  throw var12;
               }
            }

            ConsoleOut.println("");
            ConsoleOut.println("Starting Services");
            li = serviceList.listIterator(0);

            for (int var15 = 15 / sizeOfService; li.hasNext(); progress += var15) {
               String serviceName = (String)li.next();
               Service service = (Service)serviceMap.get(serviceName);

               try {
                  if (!Boolean.valueOf(PersistenceInitializer.onSAS())) {
                     ((MEServer)Starter.getNewServerClassInstance()).setSplashMessage("Starting the " + serviceName + " ...", progress);
                  }

                  service.start();
                  print(serviceName, " STARTED ");
               } catch (Exception var11) {
                  print(serviceName, " FAILED ");
                  li.remove();
                  throw var11;
               }

               startedServices.add(serviceName);
            }
         } finally {
            System.out.println("initServices :: createdServices :: " + createdServices);
            System.out.println("initServices :: startedServices :: " + startedServices);
         }
      }
   }

   private static boolean destroySafeServices() {
      ConsoleOut.println("");
      ConsoleOut.println("Stopping WebService in SafeMode");
      boolean serviceStopped = true;

      try {
         webService.stop();
         print("WebService", " STOPPED ");
      } catch (Exception var3) {
         var3.printStackTrace();
         serviceStopped = false;
      }

      ConsoleOut.println("");
      ConsoleOut.println("Destroying WebService in SafeMode");

      try {
         webService.destroy();
         print("WebService", "DESTROYED");
      } catch (Exception var2) {
         var2.printStackTrace();
         serviceStopped = false;
      }

      return serviceStopped;
   }

   public static boolean destroyServices() {
      if (Starter.isSafeStart()) {
         return destroySafeServices();
      } else {
         boolean serviceStopped = true;
         ListIterator li = startedServices.listIterator(startedServices.size());
         boolean hasServices = li.hasPrevious();
         if (hasServices) {
            ConsoleOut.println("Stopping Services");
         }

         while (li.hasPrevious()) {
            String serviceName = (String)li.previous();
            Service service = (Service)serviceMap.get(serviceName);

            try {
               service.stop();
            } catch (Exception var7) {
               var7.printStackTrace();
               serviceStopped = false;
               continue;
            }

            print(serviceName, " STOPPED ");
         }

         if (hasServices) {
            ConsoleOut.println("Destroying Services");
         }

         li = createdServices.listIterator(createdServices.size());

         while (li.hasPrevious()) {
            String serviceName = (String)li.previous();
            Service service = (Service)serviceMap.get(serviceName);

            try {
               li.remove();
               service.destroy();
            } catch (Exception var6) {
               var6.printStackTrace();
               serviceStopped = false;
               continue;
            }

            print(serviceName, "DESTROYED");
         }

         return serviceStopped;
      }
   }

   private static void print(String serviceName, String status) {
      ConsoleOut.print(serviceName);

      for (int i = serviceName.length(); i < 50; i++) {
         ConsoleOut.print(" ");
      }

      ConsoleOut.println("[" + status + "]");
   }

   public static void main(String[] args) throws Exception {
      System.out.println("::");
      ServiceStarter ss = new ServiceStarter();
      initServices();
      destroyServices();
   }
}
