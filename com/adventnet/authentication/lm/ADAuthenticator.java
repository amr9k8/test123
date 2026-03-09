package com.adventnet.authentication.lm;

import com.adventnet.authentication.PAM;
import com.adventnet.authentication.PAMException;
import com.adventnet.authentication.util.ADUtils;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;

public class ADAuthenticator extends Authenticator {
   protected static final Logger LOGGER = Logger.getLogger(ADAuthenticator.class.getName());

   @Override
   public boolean authenticate() throws LoginException {
      boolean result = false;
      boolean ssl = false;

      try {
         String domain = this.request.getParameter(PAM.DOMAINNAME);
         ArrayList<String> dclist = new ArrayList<>();
         Column column = Column.getColumn("ActiveDirectoryInfo", "DEFAULTDOMAIN");
         Criteria criteria = new Criteria(column, domain, 0);
         DataObject dataObject = DataAccess.get("ActiveDirectoryInfo", criteria);
         Row row = dataObject.getFirstRow("ActiveDirectoryInfo");
         String serverName = (String)row.get("SERVERNAME");
         String secServerName = (String)row.get("SECONDARYSERVERNAME");
         ssl = (Boolean)row.get("ISSSL");
         dclist.add(serverName);
         this.updateBadLogin = false;
         if (secServerName != null) {
            for (String dc : secServerName.split(",")) {
               dclist.add(dc);
            }
         }

         if (domain == null) {
            domain = (String)row.get("DEFAULTDOMAIN");
         }

         String userName = (String)row.get("USERNAME");
         String pword = (String)row.get("PASSWORD");
         String autoImport = this.request.getSession().getServletContext().getInitParameter("AUTO_IMPORT_USER");
         if (autoImport == null) {
            autoImport = "TRUE";
         }

         if ("TRUE".equals(autoImport) && !this.accountDO.containsTable("AaaAccount")) {
            Properties props = null;

            for (Object dc : dclist) {
               try {
                  props = ADUtils.getADUserProps(domain, dc.toString(), userName, pword, ssl);
               } catch (Exception var21) {
                  props = null;
               }

               if (props != null) {
                  break;
               }
            }

            if (props == null) {
               throw new LoginException(
                  "No account is configured as well as could not fetch the user " + this.loginName + " from AD: DCLIST is " + dclist.toString()
               );
            }

            LOGGER.log(Level.FINE, "Importing new User ***** present in AD");
            AuthDBUtil.addAccountDO(this.loginName, domain, this.serviceName, this.request.getSession().getServletContext().getInitParameter("DEFAULT_ROLE"));
            this.accountDO = AuthDBUtil.getAccountDO(this.loginName, this.serviceName, domain);
         }

         if (this.accountDO == null) {
            throw new PAMException("Account DO fetched is null");
         } else if (!this.accountDO.containsTable("AaaAccount")) {
            throw new LoginException("No such account configured for the user");
         } else {
            String dUserName = null;
            if (this.loginName.indexOf("\\") != -1) {
               dUserName = this.loginName.substring(this.loginName.indexOf("\\") + 1, this.loginName.length());
            } else {
               dUserName = this.loginName;
            }

            int counter = 0;

            for (Object dc : dclist) {
               try {
                  result = this.authenticateUser(dc.toString(), domain, dUserName.trim(), this.password, ssl);
               } catch (Exception var22) {
                  try {
                     this.authenticateUser(dc.toString(), domain, userName, pword, ssl);
                  } catch (Exception var20) {
                     LOGGER.log(Level.SEVERE, "Domain controller " + dc + " is down");
                     counter++;
                  }
                  continue;
               }

               if (result) {
                  break;
               }
            }

            LOGGER.log(Level.FINE, "Authentication Result for User {0} is {1}", new Object[]{"*****", result});
            if (!result) {
               if (counter == dclist.size()) {
                  throw new LoginException("Domain Controller " + dclist + "is down");
               } else {
                  throw new LoginException("Invalid loginName/password");
               }
            } else {
               return result;
            }
         }
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception occured in Native Authentication");
         LoginException le = new LoginException(var23.getMessage());
         le.initCause(var23);
         throw le;
      }
   }

   public boolean authenticateLocally() throws LoginException {
      return super.authenticate();
   }

   public native boolean authenticateUser(String var1, String var2, String var3, String var4, boolean var5) throws Exception;

   public native Object getDCNames(String var1) throws Exception;

   public void nativeLog(String str) {
      LOGGER.log(Level.INFO, "Authentication Log Message : {0}", str);
   }

   public void nativeDebugMsg(String str) {
      logger.log(Level.INFO, "Authentication debug Log Message : {0}", str);
   }

   static {
      if (System.getProperty("os.name").indexOf("Windows") != -1) {
         System.loadLibrary("ADAuth");
         System.loadLibrary("ADAuthWmi");
      }
   }
}
