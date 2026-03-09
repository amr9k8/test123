package com.manageengine.ads.fw.onpremise.loadbalancing;

import com.adventnet.db.adapter.postgres.PostgresConfUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.ads.fw.db.adapter.postgres.ADSPostgresConfUtil;
import com.manageengine.ads.fw.db.adapter.postgres.ADSPostgresConfUtil.HBAFields;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.http.conn.util.InetAddressUtils;

public class BundledDBHandler {
   private static final String ADS_POSTGRES_EXT_CONF_FILENAME = ClusterUtil.getClusterParam("PG_CONF_FILE_NAME", "01adsframework_ext.conf");
   private static final String POSTGRES_CONF_FILENAME = "postgresql.conf";
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static Properties prepareConfig() throws ClusterException, Exception {
      new HashMap();
      Properties primaryDBProps = null;
      primaryDBProps = PersistenceInitializer.getDBProps(ClusterUtil.getDBParamsConfPath());
      String hostName = StartupUtil.getProductDetails("HOST", null);
      if (hostName == null) {
         try {
            hostName = InetAddress.getLocalHost().getHostName();
         } catch (UnknownHostException var5) {
            throw new ClusterException("ads.cluster.problem_in_network_config", var5);
         }
      }

      String primaryDBHost = RelationalAPI.getInstance().getDBAdapter().getDBProps().getProperty("host");
      if ("localhost".equals(primaryDBHost) || CommonUtil.isLoopbackAddress(primaryDBHost)) {
         primaryDBHost = hostName;
      }

      String primaryDBPort = String.valueOf(RelationalAPI.getInstance().getDBAdapter().getDBProps().get("Port"));
      primaryDBProps.put("ds_name", "default");
      primaryDBProps.put("url", ClusterUtil.getUpdatedDBConnUrl(primaryDBProps.getProperty("url"), primaryDBHost, primaryDBPort));
      return primaryDBProps;
   }

   public static void grantPostgresAccessForHosts(List<String> hosts) {
      if (hosts != null) {
         for (int i = 0; i < hosts.size(); i++) {
            String hostName = hosts.get(i);

            try {
               grantAccessToBoundIPs(hostName);
            } catch (IOException var4) {
               logger.log(Level.INFO, "Error while granting access to host", (Throwable)var4);
            }
         }
      }
   }

   public static void removeAccessToDB(Map<String, Object> nodeDetails) {
      if (nodeDetails == null) {
         logger.log(Level.SEVERE, "nodeDetails is NULL in removeAccessToDB");
         throw new IllegalArgumentException("Node details cannot be null");
      } else {
         logger.log(Level.INFO, "Removing Nodes : {0}: {1}", new Object[]{nodeDetails.get("NODE_IP"), nodeDetails.get("NODE_PORT")});
         String hostName = (String)nodeDetails.get("NODE_IP");

         try {
            revokeAccessToBoundIps(hostName);
         } catch (IOException var3) {
            logger.log(Level.INFO, "Error while revoking access to db", (Throwable)var3);
         }
      }
   }

   private static void grantAccessToBoundIPs(String host) throws IOException {
      InetAddress[] inetAddresses = InetAddress.getAllByName(host);
      String authMode = ADSPostgresConfUtil.getAuthMode();

      for (int i = 0; i < inetAddresses.length; i++) {
         InetAddress address = inetAddresses[i];
         if (address instanceof Inet4Address) {
            logger.log(Level.INFO, "Granding DB Access for Host (/32) : {0}", address.getHostAddress());
            PostgresConfUtil.grantAccessForHost(address.getHostAddress() + "/32", "all", "all", authMode, "host", false);
         }

         if (address instanceof Inet6Address) {
            logger.log(Level.INFO, "Granding DB Access for Host (/128): {0}", address.getHostAddress());
            PostgresConfUtil.grantAccessForHost(address.getHostAddress() + "/128", "all", "all", authMode, "host", false);
         }
      }

      if (!InetAddressUtils.isIPv4Address(host) && !InetAddressUtils.isIPv6Address(host)) {
         logger.log(Level.INFO, "Granding DB Access for Host name: {0}", host);
         PostgresConfUtil.grantAccessForHost(host.toLowerCase(), "all", "all", authMode, "host", false);
      }
   }

   private static void revokeAccessToBoundIps(String host) throws IOException {
      InetAddress[] inetAddresses = InetAddress.getAllByName(host);

      for (int i = 0; i < inetAddresses.length; i++) {
         InetAddress address = inetAddresses[i];
         if (address instanceof Inet4Address) {
            logger.log(Level.INFO, "Revoking DB Access for Host (/32) : {0}", address.getHostAddress());
            PostgresConfUtil.revokeAccessForHost(address.getHostAddress() + "/32", "all", false);
         }

         if (address instanceof Inet6Address) {
            logger.log(Level.INFO, "Revoking DB Access for Host (/128): {0}", address.getHostAddress());
            PostgresConfUtil.revokeAccessForHost(address.getHostAddress() + "/128", "all", false);
         }
      }

      logger.log(Level.INFO, "Revoking DB Access for Host name: {0}", host);
      PostgresConfUtil.revokeAccessForHost(host.toLowerCase(), "all", false);
   }

   public static void setPostgresConfValue(String key, String value) throws Exception {
      FileWriter writer = null;
      FileReader fileReader = null;
      StringBuilder builder = new StringBuilder();
      String extConfDir = System.getProperty("db.home") + File.separator + "ext_conf" + File.separator;
      File adsFrameworkConf = new File(System.getProperty("db.home") + File.separator + "data" + File.separator + "postgresql.conf");
      if (new File(extConfDir).exists()) {
         adsFrameworkConf = new File(extConfDir + ADS_POSTGRES_EXT_CONF_FILENAME);
         adsFrameworkConf.getAbsoluteFile().createNewFile();
      }

      fileReader = new FileReader(adsFrameworkConf);
      BufferedReader reader = new BufferedReader(fileReader);
      String line = null;
      boolean isFound = false;

      try {
         while ((line = reader.readLine()) != null) {
            if (line.startsWith(key)) {
               line = key + " = " + value;
               isFound = true;
            }

            builder.append(line).append(System.lineSeparator());
         }

         if (!isFound) {
            builder.append(key).append(" = ").append(value).append(System.lineSeparator());
         }

         writer = new FileWriter(adsFrameworkConf);
         writer.write(builder.toString());
         writer.close();
      } finally {
         CommonUtil.closeSilently(new AutoCloseable[]{reader});
         CommonUtil.closeSilently(new AutoCloseable[]{writer});
      }
   }

   public static void purgePGSQLExtConfig() {
      try {
         File adsPostgresConf = new File(System.getProperty("db.home") + File.separator + "ext_conf" + File.separator + ADS_POSTGRES_EXT_CONF_FILENAME);
         if (adsPostgresConf.exists()) {
            adsPostgresConf.delete();
         }
      } catch (Exception var1) {
         logger.log(Level.INFO, "Error in purgePGSQLExtConfig", (Throwable)var1);
      }
   }

   public static void cleanUpHostAccess() {
      try {
         logger.log(Level.INFO, "Inside cleanup pghba");
         if (!ClusterUtil.isClusteringEnabled()) {
            return;
         }

         List<Properties> props = ADSPostgresConfUtil.getExistingConfFileRecords();
         List<String> hostNames = ClusterUtil.getAllNodeHostNames();

         for (int i = 0; i < props.size(); i++) {
            String addr = (String)props.get(i).get(HBAFields.ADDRESS);
            if (!hostNames.contains(addr) && !"127.0.0.1/32".equals(addr)) {
               logger.log(Level.INFO, "revoking for addr:{0}", addr);
               PostgresConfUtil.revokeAccessForHost(addr, "all", false);
            }
         }

         grantPostgresAccessForHosts(hostNames);
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }
   }
}
