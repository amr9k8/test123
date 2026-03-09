package com.adventnet.iam.security.antivirus;

import com.adventnet.iam.security.IAMSecurityException;
import com.zoho.waf.api.ma.AntiMalwareClientProvider;
import com.zoho.waf.api.ma.client.AntiMalwareClient;
import com.zoho.waf.api.ma.client.icap.ICAPVendorAV;
import com.zoho.waf.api.ma.client.icap.IcapAvConfiguration;
import com.zoho.waf.api.ma.error.MalwareException;
import com.zoho.waf.api.ma.zohomalware.ZohoMalwareConfiguration;
import com.zoho.waf.api.ma.zohomalware.ZohoMalwareScannerClient;
import java.util.ArrayList;
import java.util.List;

public class AntivirusConfiguration {
   private final ZohoMalwareConfiguration zohoMalwareConfiguration;
   private final IcapAvConfiguration icapAvConfig;

   private AntivirusConfiguration(ZohoMalwareConfiguration zohoMalwareConfiguration, IcapAvConfiguration icapAvConfig) {
      this.zohoMalwareConfiguration = zohoMalwareConfiguration;
      this.icapAvConfig = icapAvConfig;
   }

   public static AntivirusConfiguration init(ZohoMalwareConfiguration zohoMalwareConfiguration, String... configClasses) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      ClassLoader cl = Thread.currentThread().getContextClassLoader();
      IcapAvConfiguration icapConfiguration = null;
      if (configClasses != null) {
         for (String configClass : configClasses) {
            if (configClass != null) {
               Object obj = cl.loadClass(configClass).newInstance();
               if (obj instanceof IcapAvConfiguration) {
                  icapConfiguration = (IcapAvConfiguration)obj;
               }
            }
         }
      }

      return new AntivirusConfiguration(zohoMalwareConfiguration, icapConfiguration);
   }

   public AntiMalwareClientProvider newAntiMalwareClientProvider() {
      return new AntiMalwareClientProvider() {
         public List<AntiMalwareClient> getAntiMalwareClients() {
            try {
               List<AntiMalwareClient> avVendors = new ArrayList<>();
               if (AntivirusConfiguration.this.zohoMalwareConfiguration != null) {
                  avVendors.add(ZohoMalwareScannerClient.getInstance(AntivirusConfiguration.this.zohoMalwareConfiguration));
               }

               if (AntivirusConfiguration.this.icapAvConfig != null) {
                  avVendors.add(ICAPVendorAV.newInstance(AntivirusConfiguration.this.icapAvConfig));
               }

               return avVendors.isEmpty() ? null : avVendors;
            } catch (MalwareException var2) {
               throw new IAMSecurityException(var2.getMessage());
            }
         }
      };
   }

   public ZohoMalwareConfiguration getZohoMalwareConfiguration() {
      return this.zohoMalwareConfiguration;
   }

   public IcapAvConfiguration getIcapAvConfig() {
      return this.icapAvConfig;
   }
}
