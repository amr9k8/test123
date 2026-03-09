package com.adventnet.authentication.radius;

import com.adventnet.authentication.PAM;
import com.adventnet.authentication.lm.Authenticator;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.theorem.radius3.AttributeList;
import com.theorem.radius3.ClientReceiveException;
import com.theorem.radius3.ClientSendException;
import com.theorem.radius3.RADIUSClient;
import com.theorem.radius3.RADIUSException;
import com.theorem.radius3.dictionary.DefaultDictionary;
import com.theorem.radius3.radutil.Util;
import com.zoho.mickey.bean.BeanHelper;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;

public class RadiusAuthenticator extends Authenticator {
   static Logger logger = Logger.getLogger(RadiusAuthenticator.class.getName());
   private static InetAddress ourIP = null;
   private static InetAddress clientAddress = null;

   @Override
   public boolean authenticate() throws LoginException {
      boolean isSuccess = false;
      this.updateBadLogin = false;
      String domain = this.request.getParameter(PAM.DOMAINNAME);
      if (domain != null && domain.equalsIgnoreCase("local")) {
         this.request.getSession().setAttribute("DOMAINNAME", "LOCAL");
         return super.authenticate();
      } else {
         try {
            if (this.accountDO.containsTable("AaaAccount")) {
               isSuccess = this.radiusAuthenticate(this.loginName, this.password);
               this.request.getSession().setAttribute("DOMAINNAME", "RADIUS");
            } else {
               isSuccess = false;
            }

            if (!isSuccess) {
               throw new LoginException("Invalid loginName/password");
            } else {
               return isSuccess;
            }
         } catch (Exception var4) {
            logger.log(Level.FINE, "", (Throwable)var4);
            throw new LoginException("Invalid loginName/password");
         }
      }
   }

   public boolean radiusAuthenticate(String name, String password) {
      boolean flg = false;
      RADIUSClient r = null;
      String radiusServer = null;
      String radiusSecret = "";
      String clientId = "localhost";
      int port = 1812;
      int retries = 1;
      String authType = "PAP";

      try {
         DataObject dobj = BeanHelper.getPersistenceBean().get("AAARadiusConfig", (Criteria)null);
         if (!dobj.containsTable("AAARadiusConfig")) {
            return false;
         }

         Row radiusRow = dobj.getFirstRow("AAARadiusConfig");
         radiusServer = (String)radiusRow.get("SERVER_NAME");
         port = (Integer)radiusRow.get("SERVER_PORT");
         authType = (String)radiusRow.get("SERVER_PROTOCOL");
         radiusSecret = (String)radiusRow.get("SERVER_SECRET");
         retries = (Integer)radiusRow.get("RETRIES");
         int timeOut = radiusRow.get("TIMEOUT") != null ? (Integer)radiusRow.get("TIMEOUT") : 10000;
         r = new RADIUSClient(radiusServer, port, radiusSecret, timeOut);
         r.addDictionary(new DefaultDictionary());
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "Radius failed: ", (Throwable)var20);
      }

      r.setDebug(true);

      for (int l = 0; l < retries && !flg; l++) {
         logger.log(Level.FINEST, "\n---------------------------- Authentication (" + authType + ")----------------------------");
         int result = 0;

         try {
            AttributeList aList = new AttributeList();
            if (clientAddress != null) {
               aList.addAttribute(4, ourIP);
            }

            if (clientId != null) {
               aList.addAttribute(32, clientId);
            }

            aList.addAttribute(5, 1);
            if (authType.equals("PAP")) {
               logger.log(Level.FINEST, "User name is ***** alist is=" + aList);
               result = r.authenticate(name, password, aList);
               AttributeList responseList = r.getAttributes();
               logger.log(Level.FINEST, "User name is=*****");
            } else if (authType.equals("CHAP")) {
               aList.addAttribute(1, name);
               result = r.authenticate(password.getBytes(), aList);
            } else if (authType.equals("MSCHAP")) {
               aList.addAttribute(1, Util.toUTF8(name));

               try {
                  r.createMSCHAP(password.getBytes(), aList);
               } catch (RADIUSException var17) {
                  logger.log(Level.SEVERE, "Can't access the DES encoding algorithm -:", (Throwable)var17);
               }

               result = r.authenticate(aList);
            } else if (authType.equals("MSCHAP2")) {
               aList.addAttribute(1, Util.toUTF8(name));

               try {
                  r.createMSCHAP2(RADIUSClient.getBytes(name), RADIUSClient.getBytes(password), aList);
               } catch (RADIUSException var16) {
                  logger.log(Level.FINEST, "Can't access the DES encoding algorithm -:", (Throwable)var16);
               }

               result = r.authenticate(aList);
            } else {
               logger.log(Level.SEVERE, "Unknown authentication type: " + authType);
            }

            switch (result) {
               case 0:
                  logger.log(Level.SEVERE, "Received bad packet: " + r.getErrorString());
                  break;
               case 2:
                  logger.log(Level.INFO, "Authenticated");
                  flg = true;
                  break;
               case 3:
                  logger.log(Level.SEVERE, "Failed to authenticate");
                  break;
               case 11:
                  logger.log(Level.SEVERE, "Access was challenged. Can't handle this yet.");
            }
         } catch (ClientReceiveException var18) {
            logger.log(Level.SEVERE, "Radius authentication failed: ", (Throwable)var18);
         } catch (ClientSendException var19) {
            logger.log(Level.SEVERE, "Radius authentication failed: ", (Throwable)var19);
         }
      }

      return flg;
   }

   static {
      try {
         clientAddress = InetAddress.getLocalHost();
         ourIP = InetAddress.getByName(clientAddress.getCanonicalHostName());
      } catch (UnknownHostException var1) {
         logger.log(Level.SEVERE, "Exception occurred while getting client address :: ", (Throwable)var1);
      }
   }
}
