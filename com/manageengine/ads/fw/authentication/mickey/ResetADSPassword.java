package com.manageengine.ads.fw.authentication.mickey;

import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.ProductDataProvider;
import java.io.File;
import java.io.FileInputStream;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.Properties;
import org.json.JSONObject;

public class ResetADSPassword {
   private String separator;

   public ResetADSPassword() {
      this.separator = File.separator;
   }

   public static void main(String[] args) throws Exception {
      PrintWriter out = new PrintWriter(System.out, true);
      String filePath = System.getProperty("SERVER_HOME") + File.separator + "conf" + File.separator + "database_params.conf";
      FileInputStream fis = null;
      Properties dbPro = new Properties();

      try {
         fis = new FileInputStream(new File(filePath));
         dbPro.load(fis);
      } catch (Exception var13) {
         var13.printStackTrace();
      } finally {
         if (fis != null) {
            fis.close();
         }
      }

      String connectionURL = dbPro.getProperty("url");
      String user = dbPro.getProperty("username");
      String pwd = dbPro.getProperty("password");
      String driverName = dbPro.getProperty("drivername");
      Class.forName(driverName);
      ProductDataProvider productData = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
      JSONObject data = productData.getOfflineDefaultAdminCredentials();
      out.println(
         executeQuery(
            connectionURL,
            user,
            pwd,
            "update  AAAPassword  SET  PASSWORD='"
               + data.get("PASSWORD")
               + "', SALT='"
               + data.get("SALT")
               + "' where PASSWORD_ID='"
               + data.get("PASSWORD_ID")
               + "'"
         )
      );
   }

   private static String executeQuery(String conUrl, String user, String pword, String query) throws Exception {
      String message = "Password Reset to 'admin' !!!";
      String dbUrl = null;
      Connection conn = null;
      Statement stmt = null;

      try {
         conn = DriverManager.getConnection(conUrl, user, pword);
         stmt = conn.createStatement();
         stmt.executeUpdate(query);
      } catch (Exception var21) {
         message = var21.getMessage();
      } finally {
         try {
            if (conn != null && !conn.isClosed()) {
               conn.close();
            }
         } catch (Exception var20) {
            var20.printStackTrace();
         }

         try {
            if (stmt != null) {
               stmt.close();
            }
         } catch (Exception var19) {
            var19.printStackTrace();
         }
      }

      return message;
   }
}
