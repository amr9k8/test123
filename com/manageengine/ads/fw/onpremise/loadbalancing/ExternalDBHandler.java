package com.manageengine.ads.fw.onpremise.loadbalancing;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.ads.fw.ha.HAClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.io.FileInputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jgroups.Address;
import org.jgroups.util.RspList;

public class ExternalDBHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static Properties prepareConfigurationForExternalDB() throws ClusterException {
      new HashMap();
      Properties primaryDBProps = null;

      try {
         primaryDBProps = PersistenceInitializer.getDBProps(ClusterUtil.getDBParamsConfPath());
      } catch (Exception var4) {
         throw new ClusterException("ads.cluster.externaldb.error_fetching_db_config", var4);
      }

      String primaryHost = RelationalAPI.getInstance().getDBAdapter().getDBProps().getProperty("host");
      if (!"localhost".equals(primaryHost) && !CommonUtil.isLoopbackAddress(primaryHost)) {
         String primaryDBPort = String.valueOf(RelationalAPI.getInstance().getDBAdapter().getDBProps().get("Port"));
         primaryDBProps.put("ds_name", "default");
         primaryDBProps.put("url", ClusterUtil.getUpdatedDBConnUrl(primaryDBProps.getProperty("url"), primaryHost, primaryDBPort));
         primaryDBProps.put("password", primaryDBProps.getProperty("password"));
         return primaryDBProps;
      } else {
         throw new ClusterException("ads.cluster.externaldb.use_hostname_or_nonloopback");
      }
   }

   static void copyBcpFilesToSecondaries(List<String> nodeNames) {
      FileInputStream fis = null;
      FileInputStream fisBcpRll = null;

      try {
         List<Address> addresses = ClusterManager.getInstance().getAddrOfNodes(nodeNames);
         HashMap<String, Object> data = new HashMap<>();
         File bcpExe = new File(System.getProperty("product.home") + File.separator + "bin" + File.separator + "BCP.EXE");
         File bcpRll = new File(System.getProperty("product.home") + File.separator + "bin" + File.separator + "BCP.RLL");
         if (bcpExe.exists() && bcpRll.exists()) {
            fis = new FileInputStream(bcpExe);
            byte[] bytes = new byte[fis.available()];
            fis.read(bytes);
            data.put("BCP_EXE", bytes);
            fisBcpRll = new FileInputStream(bcpRll);
            bytes = new byte[fisBcpRll.available()];
            fisBcpRll.read(bytes);
            data.put("BCP_RLL", bytes);
            data.put("OPERATION", "COPY_BCP_FILES");
            RspList var8 = ClusterManager.getInstance().sendMessage(data, addresses, 30000L);
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, "Error in ExternalDBHandler.copyBcpFilesToSecondaries", var12.getMessage());
      } finally {
         CommonUtil.closeSilently(new AutoCloseable[]{fis});
         CommonUtil.closeSilently(new AutoCloseable[]{fisBcpRll});
      }
   }

   public static void doPreCheck(String dbName, Properties dbProps) throws ClusterException, Exception {
      doPreCheck(dbName, dbProps, null);
   }

   public static void doPreCheck(String dbName, Properties dbProps, String password) throws ClusterException, Exception {
      Connection conn = null;

      try {
         String url = dbProps.getProperty("url");
         String user = dbProps.getProperty("username");
         String pass = password == null ? dbProps.getProperty("password") : password;
         if ("mssql".equals(dbName)) {
            Class.forName("net.sourceforge.jtds.jdbc.Driver");
            if (!HAClusterUtil.isMSSQLNativeClientInstalled()) {
               throw new ClusterException("ads.cluster.secondary_db.mssql_native_client");
            }
         } else if ("mysql".equals(dbName)) {
            Class.forName("org.gjt.mm.mysql.Driver");
         } else if ("postgres".equals(dbName)) {
            Class.forName("org.postgresql.Driver");
         }

         try {
            conn = DriverManager.getConnection(url, user, pass);
         } catch (Exception var12) {
            throw new ClusterException("ads.cluster.secondary_db.error_while_access", var12);
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, "Secondary cannot access db", (Throwable)(var13.getCause() != null ? var13.getCause() : var13));
         throw var13;
      } finally {
         CommonUtil.closeSilently(new AutoCloseable[]{conn});
      }
   }
}
