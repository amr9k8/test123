package com.manageengine.ads.fw.ssl;

import com.adventnet.mfw.service.WebService;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SSLWebService extends WebService {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public void start() throws Exception {
      SSLInterface sslImpl = ADSObjectBuilder.getInstance().getSSLImpl();

      try {
         if (sslImpl.isSSLEnabled()) {
            if (sslImpl.verifyKeystorePass()) {
               if (sslImpl.isKeystoreEncryptionEnabled()) {
                  logger.log(Level.INFO, "Keystore encryption enabled. Updating Keystore password in SEV");
                  System.setProperty(CommonUtil.getProductTagName() + ".keystorePass", sslImpl.getKeystorePass());
               }

               Properties props = StartupUtil.getProperties(
                  System.getProperty("server.home") + File.separator + "conf" + File.separator + "system_properties.conf"
               );
               if (props.getProperty("product.sslRedirect.enabled", Boolean.toString(false)).equals("false")) {
                  Properties keystoreProp = new Properties();
                  keystoreProp.setProperty("product.sslRedirect.enabled", Boolean.toString(true));
                  StartupUtil.storeProperties(
                     keystoreProp, System.getProperty("server.home") + File.separator + "conf" + File.separator + "system_properties.conf"
                  );
                  new XMLHandler("web.xml").updateConfidential(true);
               }
            } else {
               logger.log(Level.INFO, "Keystore Password verification failed, Hence Reverting to HTTP");
               new XMLHandler("web.xml").updateConfidential(false);
               Properties keystoreProp = new Properties();
               keystoreProp.setProperty("product.sslRedirect.enabled", Boolean.toString(false));
               StartupUtil.storeProperties(
                  keystoreProp, System.getProperty("server.home") + File.separator + "conf" + File.separator + "system_properties.conf"
               );
            }
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      logger.log(Level.INFO, "Starting tomcat service");
      super.start();
   }
}
