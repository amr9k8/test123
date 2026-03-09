package com.zoho.waf.internal;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.plugin.servlet.WAFAgentServletConfigImpl;
import com.zoho.waf.util.ConfigLocationUtil;
import com.zoho.waf.util.XMLUtil;
import java.io.File;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.FilterConfig;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.SAXException;

public class ZohoAgentConfiguration extends WAFAgentServletConfigImpl {
   private static final Logger LOGGER = Logger.getLogger(ZohoAgentConfiguration.class.getName());
   private String privateKey;

   public ZohoAgentConfiguration(FilterConfig filterConfig) throws WAFAgentException {
      super(filterConfig);
   }

   @Override
   protected void initProperties(Object object) throws WAFAgentException {
      super.initProperties(object);
      this.initPrivateKey();
   }

   private void initPrivateKey() throws WAFAgentException {
      File file = new File(ConfigLocationUtil.getAppConfDir(), "security-privatekey.xml");
      if (file.exists()) {
         try {
            Document securityDoc = XMLUtil.parse(file);
            Element securityRootElement = securityDoc.getDocumentElement();
            Element propertiesElement = XMLUtil.getFirstChildElementByTagName(securityRootElement, "properties");
            Element propertyElement = XMLUtil.getFirstChildElementByTagName(propertiesElement, "property");
            String propertyValue = XMLUtil.getAttribute(propertyElement, "value");
            if (propertyValue != null) {
               LOGGER.log(Level.FINE, "ISC private key loaded from security-privatekey.xml \"{0}\"", file);
               this.privateKey = propertyValue;
            }
         } catch (IOException | SAXException var7) {
            LOGGER.log(Level.SEVERE, "Failed to load SystemAuth Private Key from file: {0}", file);
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.SYSTEM_AUTH_KEY_INITIALIZATION_FAILED, var7);
         }
      }
   }
}
