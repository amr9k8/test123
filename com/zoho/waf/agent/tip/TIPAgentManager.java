package com.zoho.waf.agent.tip;

import com.zoho.waf.agent.WAFAgentScheduler;
import com.zoho.waf.agent.error.WAFAgentException;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.roaringbitmap.longlong.Roaring64NavigableMap;

public class TIPAgentManager {
   private static final Logger LOGGER = Logger.getLogger(TIPAgentManager.class.getName());
   private static final String DATA_FETCHER_TASK_NAME = "tipAgent";
   private static final WAFAgentScheduler AGENT_SCHEDULER = new WAFAgentScheduler(1);
   private static final Set<Indicators> LOADED_INDICATORS = new HashSet<>();
   private static TIPAgentDataFetcher tipAgentDataFetcher = new TIPAgentDataFetcher("tipAgent", TimeUnit.HOURS.toMillis(6L));
   private static boolean isDataFetcherScheduled = false;
   private static boolean isDev = false;
   private static boolean isCSDataIncluded = false;
   private static boolean isCertInIncluded = false;
   private static boolean isRBIIncluded = false;
   private static boolean isZohoIncluded = false;

   public static void setDataFetcherInterval(int interval) throws TIPAgentException {
      if (interval >= 1 && interval <= 6) {
         if (!isDataFetcherScheduled) {
            tipAgentDataFetcher = new TIPAgentDataFetcher("tipAgent", TimeUnit.HOURS.toMillis(interval));
            LOGGER.log(Level.INFO, "TIPAgent Data Fetcher Interval Set To {0} Hours", new Object[]{interval});
         } else {
            LOGGER.log(Level.WARNING, "TIPAgent Data Fetcher Already Initialised");
         }
      } else {
         throw new TIPAgentException(TIPAgentException.TIPAgentErrorCode.INVALID_INTEVRAL_PASSED.getMessage());
      }
   }

   public static String getDirectoryPath() {
      return TIPAgentConstants.TIP_AGENT_DEFAULT_DIRECTORY_PATH;
   }

   public static void setIsCSDataIncluded() {
      isCSDataIncluded = true;
   }

   public static void setIsCertInDataIncluded() {
      isCertInIncluded = true;
   }

   public static void setIsRBIDataIncluded() {
      isRBIIncluded = true;
   }

   public static void setIsZohoDataIncluded() {
      isZohoIncluded = true;
   }

   static void setDevURL() {
      isDev = true;
   }

   public static boolean isDev() {
      return isDev;
   }

   public static Set<Indicators> getLoadedIndicators() {
      return LOADED_INDICATORS;
   }

   static void initialLoad() throws TIPAgentException, WAFAgentException {
      initialLoad(Indicators.getTIPIndicators().toArray(new Indicators[0]));
      if (isCSDataIncluded) {
         addIndicators(Indicators.getCSIndicators().toArray(new Indicators[0]));
      }

      if (isCertInIncluded) {
         addIndicators(Indicators.getCertInIndicators().toArray(new Indicators[0]));
      }

      if (isRBIIncluded) {
         addIndicators(Indicators.getRBIIndicators().toArray(new Indicators[0]));
      }

      if (isZohoIncluded) {
         addIndicators(Indicators.getZohoIndicators().toArray(new Indicators[0]));
      }
   }

   static void initialLoad(Indicators[] inds) throws WAFAgentException {
      for (Indicators ind : inds) {
         LOADED_INDICATORS.add(ind);

         try {
            setBufferReader(ind);
         } catch (TIPAgentException var6) {
            LOGGER.log(Level.INFO, "Exception while Initialising {0} File, Message : {1} ", new Object[]{ind, var6});
         }
      }

      startFetcher();
   }

   private static void addIndicators(Indicators[] inds) throws TIPAgentException, WAFAgentException {
      for (Indicators ind : inds) {
         LOADED_INDICATORS.add(ind);

         try {
            setBufferReader(ind);
         } catch (TIPAgentException var6) {
            LOGGER.log(Level.INFO, "Exception while Initialising {0} File, Message : {1} ", new Object[]{ind, var6});
         }
      }

      reScheduleFetcher();
   }

   public static void addIndicator(Indicators ind) throws TIPAgentException, WAFAgentException {
      LOADED_INDICATORS.add(ind);
      reScheduleFetcher();
      setBufferReader(ind);
   }

   public static void setBufferReader(Indicators ind) throws TIPAgentException {
      try {
         if (ind == Indicators.IPV4) {
            BufferReaderManager.setIPv4();
         } else if (ind == Indicators.CS_IPV4) {
            BufferReaderManager.setCsIPv4();
         } else if (ind == Indicators.CERT_IN_IPV4) {
            BufferReaderManager.setCertInIPv4();
         } else if (ind == Indicators.IPV6) {
            BufferReaderManager.setIPv6();
         } else if (ind == Indicators.CS_IPV6) {
            BufferReaderManager.setCsIPv6();
         } else if (ind == Indicators.CERT_IN_IPV6) {
            BufferReaderManager.setCertInIPv6();
         } else if (ind == Indicators.DOMAIN) {
            BufferReaderManager.setDomain();
         } else if (ind == Indicators.CS_DOMAIN) {
            BufferReaderManager.setCsDomain();
         } else if (ind == Indicators.CERT_IN_DOMAIN) {
            BufferReaderManager.setCertInDomain();
         } else if (ind == Indicators.URL) {
            BufferReaderManager.setUrl();
         } else if (ind == Indicators.CS_URL) {
            BufferReaderManager.setCsUrl();
         } else if (ind == Indicators.CERT_IN_URL) {
            BufferReaderManager.setCertInUrl();
         } else if (ind == Indicators.TOR_IPV6) {
            BufferReaderManager.setTorIPv6();
         } else if (ind == Indicators.TOR_IPV4) {
            BufferReaderManager.setTorIPv4();
         } else if (ind == Indicators.NCIIPC_IPV4) {
            BufferReaderManager.setNCIIPCIPv4();
         } else if (ind == Indicators.NCIIPC_IPV6) {
            BufferReaderManager.setNCIIPCIPv6();
         } else if (ind == Indicators.NCIIPC_DOMAIN) {
            BufferReaderManager.setNCIIPCDomain();
         } else if (ind == Indicators.NCIIPC_URL) {
            BufferReaderManager.setNCIIPCUrl();
         } else if (ind == Indicators.RBI_IPV4) {
            BufferReaderManager.setRBIIPv4();
         } else if (ind == Indicators.RBI_IPV6) {
            BufferReaderManager.setRBIIPv6();
         } else if (ind == Indicators.RBI_DOMAIN) {
            BufferReaderManager.setRBIDomain();
         } else if (ind == Indicators.RBI_URL) {
            BufferReaderManager.setRBIUrl();
         } else if (ind == Indicators.ZOHO_IPV4) {
            BufferReaderManager.setZohoIPv4();
         } else if (ind == Indicators.ZOHO_IPV6) {
            BufferReaderManager.setZohoIPv6();
         } else if (ind == Indicators.ZOHO_DOMAIN) {
            BufferReaderManager.setZohoDomain();
         } else if (ind == Indicators.ZOHO_URL) {
            BufferReaderManager.setZohoUrl();
         } else {
            LOGGER.log(Level.SEVERE, "Invalid Inidcator Type : {0} ", new Object[]{ind});
         }
      } catch (IOException var2) {
         LOGGER.log(Level.SEVERE, "Exception occured while initialising file : {0}, Message : {1} ", new Object[]{ind.getIndicatorType(), var2});
      }
   }

   public static BufferReader getBufferReader(Indicators ind) {
      return BufferReaderManager.getBufferReader(ind);
   }

   public static Roaring64NavigableMap getIndicatorBitMap(Indicators ind) {
      switch (ind) {
         case TOR_IPV4:
            return BufferReaderManager.getTorIPv4BitMap();
         case CS_IPV4:
            return BufferReaderManager.getCsIPv4BitMap();
         default:
            return null;
      }
   }

   public static boolean isIndicatorInitialised(Indicators ind) {
      switch (ind) {
         case TOR_IPV4:
         case CS_IPV4:
            return getIndicatorBitMap(ind) != null;
         default:
            return getBufferReader(ind) != null;
      }
   }

   private static synchronized void startFetcher() throws WAFAgentException {
      if (!isDataFetcherScheduled) {
         LOGGER.log(Level.INFO, "Initialised TIPAgent Data Fetcher ");
         AGENT_SCHEDULER.scheduleTask(tipAgentDataFetcher);
         isDataFetcherScheduled = true;
      }
   }

   private static synchronized void stopFetcher() throws WAFAgentException {
      AGENT_SCHEDULER.stopTask("tipAgent");
      isDataFetcherScheduled = false;
   }

   static void reScheduleFetcher() throws WAFAgentException {
      stopFetcher();
      startFetcher();
   }
}
