package com.zoho.mickey.server.readonly;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.framework.utils.FileUtils;
import com.zoho.mickey.MEHelper;
import java.io.File;
import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class ROUtil {
   private static final Logger LOGGER = Logger.getLogger(ROUtil.class.getName());
   private static String serverIP;
   private static ROServerConfig config = null;
   private static ContextHandler contextHandler = null;
   public static final String CONTEXT = "context";
   public static final String RODATA = "ro_data";

   public static void createSecret(String server) throws DataAccessException {
      DataObject dobj = DataAccess.get("ROInfo", new Criteria(Column.getColumn("ROInfo", "SERVER"), server, 0));
      if (dobj.containsTable("ROInfo")) {
         Row row = dobj.getFirstRow("ROInfo");
         row.set("SECRET", UUID.randomUUID().toString());
         dobj.updateRow(row);
         DataAccess.update(dobj);
      } else {
         Row ro_row = new Row("ROInfo");
         ro_row.set("SERVER", server);
         ro_row.set("SECRET", UUID.randomUUID().toString());
         DataObject roObj = new WritableDataObject();
         roObj.addRow(ro_row);
         DataAccess.add(roObj);
      }
   }

   public static String getServerIP() {
      if (serverIP != null) {
         return serverIP;
      } else {
         List<String> addresses = getIPAddresses();
         if (addresses.size() <= 1 && addresses.size() != 0) {
            return serverIP = addresses.get(0);
         } else {
            throw new RuntimeException("Either no IP address is assigned or more than one IP addresses are assigned.");
         }
      }
   }

   public static List<String> getIPAddresses() {
      try {
         return Collections.list(NetworkInterface.getNetworkInterfaces()).stream().filter(ROUtil::isValidInterface).flatMap(nift -> {
            return nift.getInterfaceAddresses().stream();
         }).map(address -> {
            return address.getAddress();
         }).filter(address -> {
            return address instanceof Inet4Address;
         }).map(address -> {
            return address.getHostAddress();
         }).collect(Collectors.toList());
      } catch (SocketException var1) {
         throw new RuntimeException("Exception occurred while obtaining IP addresses of current server");
      }
   }

   private static boolean isValidInterface(NetworkInterface nif) {
      try {
         return nif.isUp() && !nif.isLoopback();
      } catch (SocketException var2) {
         throw new RuntimeException("Exception occurred while checking network Interface", var2);
      }
   }

   public static ROServerConfig getROConfig() throws Exception {
      if (config != null) {
         return config;
      } else {
         String confFilePath = PersistenceInitializer.getConfigurationValue("ro.conf.file") != null
            ? AppResources.SERVER_HOME + File.separator + PersistenceInitializer.getConfigurationValue("ro.conf.file")
            : AppResources.SERVER_HOME + File.separator + "conf" + File.separator + "roserver.conf";
         LOGGER.log(Level.INFO, "Loading RO server properties from file {0}", new Object[]{confFilePath});
         if (!Files.exists(Paths.get(confFilePath))) {
            if (!MEHelper.isServerReadOnly()) {
               config = new ROServerConfig();
               return config;
            } else {
               throw new Exception("RO server config file does not exist");
            }
         } else {
            Properties props = FileUtils.readPropertyFile(new File(confFilePath));
            config = new ROServerConfig();
            config.initialize(props);
            return config;
         }
      }
   }

   public static ContextHandler getContextHandler() {
      try {
         if (contextHandler != null) {
            return contextHandler;
         }

         String handlerClass = getROConfig().getContextHandler();
         if (handlerClass == null) {
            contextHandler = new ContextHandler() {};
         } else {
            contextHandler = (ContextHandler)Thread.currentThread().getContextClassLoader().loadClass(handlerClass).newInstance();
         }
      } catch (Exception var1) {
         throw new RuntimeException(var1);
      }

      return contextHandler;
   }

   public static enum supportedOperations {
      ADD_DO("addDO"),
      UPDATE_DO("updateDO"),
      UPDATE_QUERY("updateQuery"),
      DELETE_QUERY("deleteQuery");

      private String operation;

      private supportedOperations(String operation) {
         this.operation = operation;
      }

      @Override
      public String toString() {
         return this.operation;
      }

      public String getOperation() {
         return this.operation;
      }
   }
}
