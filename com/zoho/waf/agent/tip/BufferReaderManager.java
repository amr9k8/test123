package com.zoho.waf.agent.tip;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.concurrent.locks.ReentrantLock;
import org.roaringbitmap.longlong.Roaring64NavigableMap;

public class BufferReaderManager {
   private static BufferReader ipv4Reader;
   private static BufferReader certInIpv4Reader;
   private static BufferReader ipv6Reader;
   private static BufferReader csIPv6Reader;
   private static BufferReader certInIPv6Reader;
   private static BufferReader domainReader;
   private static BufferReader csDomainReader;
   private static BufferReader certInDomainReader;
   private static BufferReader urlReader;
   private static BufferReader csUrlReader;
   private static BufferReader certInUrlReader;
   private static BufferReader torIPv6Reader;
   private static BufferReader nciipcIPv4Reader;
   private static BufferReader nciipcIPv6Reader;
   private static BufferReader nciipcDomainReader;
   private static BufferReader nciipcUrlReader;
   private static BufferReader rbiIPv4Reader;
   private static BufferReader rbiIPv6Reader;
   private static BufferReader rbiDomainReader;
   private static BufferReader rbiUrlReader;
   private static BufferReader zohoIPv4Reader;
   private static BufferReader zohoIPv6Reader;
   private static BufferReader zohoDomainReader;
   private static BufferReader zohoUrlReader;
   private static Roaring64NavigableMap torIPv4BitMap;
   private static Roaring64NavigableMap csIPv4BitMap;
   private static final ReentrantLock IPV4_LOCK = new ReentrantLock();
   private static final ReentrantLock IPV6_LOCK = new ReentrantLock();
   private static final ReentrantLock DOMAIN_LOCK = new ReentrantLock();
   private static final ReentrantLock URL_LOCK = new ReentrantLock();
   private static final ReentrantLock CS_IPV4_LOCK = new ReentrantLock();
   private static final ReentrantLock CS_IPV6_LOCK = new ReentrantLock();
   private static final ReentrantLock CS_DOMAIN_LOCK = new ReentrantLock();
   private static final ReentrantLock CS_URL_LOCK = new ReentrantLock();
   private static final ReentrantLock CERT_IN_IPV4_LOCK = new ReentrantLock();
   private static final ReentrantLock CERT_IN_IPV6_LOCK = new ReentrantLock();
   private static final ReentrantLock CERT_IN_DOMAIN_LOCK = new ReentrantLock();
   private static final ReentrantLock CERT_IN_URL_LOCK = new ReentrantLock();
   private static final ReentrantLock TOR_IPV4_LOCK = new ReentrantLock();
   private static final ReentrantLock TOR_IPV6_LOCK = new ReentrantLock();
   private static final ReentrantLock NCIIPC_IPV4_LOCK = new ReentrantLock();
   private static final ReentrantLock NCIIPC_IPV6_LOCK = new ReentrantLock();
   private static final ReentrantLock NCIIPC_DOMAIN_LOCK = new ReentrantLock();
   private static final ReentrantLock NCIIPC_URL_LOCK = new ReentrantLock();
   private static final ReentrantLock RBI_IPV4_LOCK = new ReentrantLock();
   private static final ReentrantLock RBI_IPV6_LOCK = new ReentrantLock();
   private static final ReentrantLock RBI_DOMAIN_LOCK = new ReentrantLock();
   private static final ReentrantLock RBI_URL_LOCK = new ReentrantLock();
   private static final ReentrantLock ZOHO_IPV4_LOCK = new ReentrantLock();
   private static final ReentrantLock ZOHO_IPV6_LOCK = new ReentrantLock();
   private static final ReentrantLock ZOHO_DOMAIN_LOCK = new ReentrantLock();
   private static final ReentrantLock ZOHO_URL_LOCK = new ReentrantLock();
   private static final String FOLDER_PATH = TIPAgentManager.getDirectoryPath();

   public static BufferReader getBufferReader(Indicators ind) {
      switch (ind) {
         case CS_DOMAIN:
            return csDomainReader;
         case CS_IPV6:
            return csIPv6Reader;
         case CS_URL:
            return csUrlReader;
         case CERT_IN_IPV4:
            return certInIpv4Reader;
         case CERT_IN_DOMAIN:
            return certInDomainReader;
         case CERT_IN_IPV6:
            return certInIPv6Reader;
         case CERT_IN_URL:
            return certInUrlReader;
         case DOMAIN:
            return domainReader;
         case IPV4:
            return ipv4Reader;
         case IPV6:
            return ipv6Reader;
         case URL:
            return urlReader;
         case TOR_IPV6:
            return torIPv6Reader;
         case NCIIPC_IPV4:
            return nciipcIPv4Reader;
         case NCIIPC_IPV6:
            return nciipcIPv6Reader;
         case NCIIPC_DOMAIN:
            return nciipcDomainReader;
         case NCIIPC_URL:
            return nciipcUrlReader;
         case RBI_IPV4:
            return rbiIPv4Reader;
         case RBI_IPV6:
            return rbiIPv6Reader;
         case RBI_DOMAIN:
            return rbiDomainReader;
         case RBI_URL:
            return rbiUrlReader;
         case ZOHO_IPV4:
            return zohoIPv4Reader;
         case ZOHO_IPV6:
            return zohoIPv6Reader;
         case ZOHO_DOMAIN:
            return zohoDomainReader;
         case ZOHO_URL:
            return zohoUrlReader;
         default:
            return null;
      }
   }

   public static Roaring64NavigableMap getTorIPv4BitMap() {
      return torIPv4BitMap;
   }

   public static Roaring64NavigableMap getCsIPv4BitMap() {
      return csIPv4BitMap;
   }

   private static File getFile(Indicators indicators) throws TIPAgentException {
      File file = new File(FOLDER_PATH + indicators.getIndicatorType() + ".bin");
      if (!file.exists()) {
         throw new TIPAgentException(TIPAgentException.TIPAgentErrorCode.INDICATOR_NOT_READY.getMessage());
      } else {
         return file;
      }
   }

   private static BufferReader getReader(Indicators indicators) throws IOException, TIPAgentException {
      File file = getFile(indicators);
      return new BufferReader(file, indicators.getIndicatorSize(), indicators.getNumberOfMeta());
   }

   public static void setIPv4() throws IOException, TIPAgentException {
      IPV4_LOCK.lock();

      try {
         ipv4Reader = getReader(Indicators.IPV4);
      } finally {
         IPV4_LOCK.unlock();
      }
   }

   public static void setCertInIPv4() throws IOException, TIPAgentException {
      CERT_IN_IPV4_LOCK.lock();

      try {
         certInIpv4Reader = getReader(Indicators.CERT_IN_IPV4);
      } finally {
         CERT_IN_IPV4_LOCK.unlock();
      }
   }

   public static void setIPv6() throws IOException, TIPAgentException {
      IPV6_LOCK.lock();

      try {
         ipv6Reader = getReader(Indicators.IPV6);
      } finally {
         IPV6_LOCK.unlock();
      }
   }

   public static void setCsIPv6() throws IOException, TIPAgentException {
      CS_IPV6_LOCK.lock();

      try {
         csIPv6Reader = getReader(Indicators.CS_IPV6);
      } finally {
         CS_IPV6_LOCK.unlock();
      }
   }

   public static void setCertInIPv6() throws IOException, TIPAgentException {
      CERT_IN_IPV6_LOCK.lock();

      try {
         certInIPv6Reader = getReader(Indicators.CERT_IN_IPV6);
      } finally {
         CERT_IN_IPV6_LOCK.unlock();
      }
   }

   public static void setDomain() throws IOException, TIPAgentException {
      DOMAIN_LOCK.lock();

      try {
         domainReader = getReader(Indicators.DOMAIN);
      } finally {
         DOMAIN_LOCK.unlock();
      }
   }

   public static void setCsDomain() throws IOException, TIPAgentException {
      CS_DOMAIN_LOCK.lock();

      try {
         csDomainReader = getReader(Indicators.CS_DOMAIN);
      } finally {
         CS_DOMAIN_LOCK.unlock();
      }
   }

   public static void setCertInDomain() throws IOException, TIPAgentException {
      CERT_IN_DOMAIN_LOCK.lock();

      try {
         certInDomainReader = getReader(Indicators.CERT_IN_DOMAIN);
      } finally {
         CERT_IN_DOMAIN_LOCK.unlock();
      }
   }

   public static void setUrl() throws IOException, TIPAgentException {
      URL_LOCK.lock();

      try {
         urlReader = getReader(Indicators.URL);
      } finally {
         URL_LOCK.unlock();
      }
   }

   public static void setCsUrl() throws IOException, TIPAgentException {
      CS_URL_LOCK.lock();

      try {
         csUrlReader = getReader(Indicators.CS_URL);
      } finally {
         CS_URL_LOCK.unlock();
      }
   }

   public static void setCertInUrl() throws IOException, TIPAgentException {
      CERT_IN_URL_LOCK.lock();

      try {
         certInUrlReader = getReader(Indicators.CERT_IN_URL);
      } finally {
         CERT_IN_URL_LOCK.unlock();
      }
   }

   public static void setTorIPv6() throws IOException, TIPAgentException {
      TOR_IPV6_LOCK.lock();

      try {
         torIPv6Reader = getReader(Indicators.TOR_IPV6);
      } finally {
         TOR_IPV6_LOCK.unlock();
      }
   }

   public static void setTorIPv4() throws IOException, TIPAgentException {
      TOR_IPV4_LOCK.lock();

      try {
         File torIPFile = getFile(Indicators.TOR_IPV4);
         Roaring64NavigableMap bitMap = new Roaring64NavigableMap();
         bitMap.deserialize(new DataInputStream(new FileInputStream(torIPFile)));
         torIPv4BitMap = bitMap;
      } finally {
         TOR_IPV4_LOCK.unlock();
      }
   }

   public static void setCsIPv4() throws IOException, TIPAgentException {
      CS_IPV4_LOCK.lock();

      try {
         File csIPv4File = getFile(Indicators.CS_IPV4);
         Roaring64NavigableMap bitMap = new Roaring64NavigableMap();
         bitMap.deserialize(new DataInputStream(new FileInputStream(csIPv4File)));
         csIPv4BitMap = bitMap;
      } finally {
         CS_IPV4_LOCK.unlock();
      }
   }

   public static void setNCIIPCIPv4() throws IOException, TIPAgentException {
      NCIIPC_IPV4_LOCK.lock();

      try {
         nciipcIPv4Reader = getReader(Indicators.NCIIPC_IPV4);
      } finally {
         NCIIPC_IPV4_LOCK.unlock();
      }
   }

   public static void setNCIIPCIPv6() throws IOException, TIPAgentException {
      NCIIPC_IPV6_LOCK.lock();

      try {
         nciipcIPv6Reader = getReader(Indicators.NCIIPC_IPV6);
      } finally {
         NCIIPC_IPV6_LOCK.unlock();
      }
   }

   public static void setNCIIPCDomain() throws IOException, TIPAgentException {
      NCIIPC_DOMAIN_LOCK.lock();

      try {
         nciipcDomainReader = getReader(Indicators.NCIIPC_DOMAIN);
      } finally {
         NCIIPC_DOMAIN_LOCK.unlock();
      }
   }

   public static void setNCIIPCUrl() throws IOException, TIPAgentException {
      NCIIPC_URL_LOCK.lock();

      try {
         nciipcUrlReader = getReader(Indicators.NCIIPC_URL);
      } finally {
         NCIIPC_URL_LOCK.unlock();
      }
   }

   public static void setRBIIPv4() throws IOException, TIPAgentException {
      RBI_IPV4_LOCK.lock();

      try {
         rbiIPv4Reader = getReader(Indicators.RBI_IPV4);
      } finally {
         RBI_IPV4_LOCK.unlock();
      }
   }

   public static void setRBIIPv6() throws IOException, TIPAgentException {
      RBI_IPV6_LOCK.lock();

      try {
         rbiIPv6Reader = getReader(Indicators.RBI_IPV6);
      } finally {
         RBI_IPV6_LOCK.unlock();
      }
   }

   public static void setRBIDomain() throws IOException, TIPAgentException {
      RBI_DOMAIN_LOCK.lock();

      try {
         rbiDomainReader = getReader(Indicators.RBI_DOMAIN);
      } finally {
         RBI_DOMAIN_LOCK.unlock();
      }
   }

   public static void setRBIUrl() throws IOException, TIPAgentException {
      RBI_URL_LOCK.lock();

      try {
         rbiUrlReader = getReader(Indicators.RBI_URL);
      } finally {
         RBI_URL_LOCK.unlock();
      }
   }

   public static void setZohoIPv4() throws IOException, TIPAgentException {
      ZOHO_IPV4_LOCK.lock();

      try {
         zohoIPv4Reader = getReader(Indicators.ZOHO_IPV4);
      } finally {
         ZOHO_IPV4_LOCK.unlock();
      }
   }

   public static void setZohoIPv6() throws IOException, TIPAgentException {
      ZOHO_IPV6_LOCK.lock();

      try {
         zohoIPv6Reader = getReader(Indicators.ZOHO_IPV6);
      } finally {
         ZOHO_IPV6_LOCK.unlock();
      }
   }

   public static void setZohoDomain() throws IOException, TIPAgentException {
      ZOHO_DOMAIN_LOCK.lock();

      try {
         zohoDomainReader = getReader(Indicators.ZOHO_DOMAIN);
      } finally {
         ZOHO_DOMAIN_LOCK.unlock();
      }
   }

   public static void setZohoUrl() throws IOException, TIPAgentException {
      ZOHO_URL_LOCK.lock();

      try {
         zohoUrlReader = getReader(Indicators.ZOHO_URL);
      } finally {
         ZOHO_URL_LOCK.unlock();
      }
   }
}
