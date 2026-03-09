package com.zoho.waf.agent.tip;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.util.IPUtil;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.roaringbitmap.longlong.Roaring64NavigableMap;

public class TIPAgent {
   private static TIPAgent tipAgent;
   private static boolean includeCSData = false;
   private static boolean includeCertInData = false;
   private static boolean includeRBIData = false;
   private static boolean includeZohoData = false;
   private static final int TOTAL_REPORTING_SOURCES = 4;

   public static synchronized void init() throws TIPAgentException, WAFAgentException {
      if (tipAgent == null) {
         tipAgent = new TIPAgent();
      }
   }

   public static void initForDev() throws TIPAgentException, WAFAgentException {
      TIPAgentManager.setDevURL();
      init();
   }

   public static synchronized void init(Indicators... ind) throws TIPAgentException, WAFAgentException {
      if (tipAgent == null) {
         tipAgent = new TIPAgent(ind);
      }
   }

   public static synchronized void initForDev(Indicators... ind) throws TIPAgentException, WAFAgentException {
      TIPAgentManager.setDevURL();
      init(ind);
   }

   public static void includeCrowdStrike() {
      includeCSData = true;
      TIPAgentManager.setIsCSDataIncluded();
   }

   public static void includeCertIn() {
      includeCertInData = true;
      TIPAgentManager.setIsCertInDataIncluded();
   }

   public static void includeRBI() {
      includeRBIData = true;
      TIPAgentManager.setIsRBIDataIncluded();
   }

   public static void includeZoho() {
      includeZohoData = true;
      TIPAgentManager.setIsZohoDataIncluded();
   }

   public static void setDataFetcherInterval(int intervalInHours) throws TIPAgentException {
      TIPAgentManager.setDataFetcherInterval(intervalInHours);
   }

   private TIPAgent(Indicators[] ind) throws TIPAgentException, WAFAgentException {
      TIPAgentManager.initialLoad(ind);
   }

   private TIPAgent() throws TIPAgentException, WAFAgentException {
      TIPAgentManager.initialLoad();
   }

   public static List<IndicatorDetails> searchIPInAgent(String search) throws TIPAgentException, WAFAgentException {
      if (IPUtil.isValidIPv4(search)) {
         return IPUtil.isPrivateIP(search) ? Collections.singletonList(IndicatorDetails.EMPTY_INDICATOR_DETAILS) : searchIPv4InAgent(search);
      } else if (IPUtil.isValidIPv6(search)) {
         return searchIPv6InAgent(search);
      } else {
         throw new TIPAgentException(TIPAgentException.TIPAgentErrorCode.INVALID_IP_ADDRESS.getMessage());
      }
   }

   private static List<IndicatorDetails> searchIPv4InAgent(String search) throws TIPAgentException, WAFAgentException {
      List<IndicatorDetails> inDetailsList = new ArrayList<>(4);
      IndicatorDetails inDetails = search(search, Indicators.IPV4);
      if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
         inDetailsList.add(inDetails);
      }

      if (includeCSData && searchBitMap(search, Indicators.CS_IPV4)) {
         inDetailsList.add(IndicatorDetails.CS_INDICATOR_DETAILS);
      }

      if (includeCertInData) {
         inDetails = search(search, Indicators.CERT_IN_IPV4);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }

         inDetails = search(search, Indicators.NCIIPC_IPV4);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }
      }

      if (includeRBIData) {
         inDetails = search(search, Indicators.RBI_IPV4);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }
      }

      if (includeZohoData) {
         inDetails = search(search, Indicators.ZOHO_IPV4);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }
      }

      return inDetailsList;
   }

   private static List<IndicatorDetails> searchIPv6InAgent(String search) throws TIPAgentException, WAFAgentException {
      List<IndicatorDetails> inDetailsList = new ArrayList<>(4);
      IndicatorDetails inDetails = search(search, Indicators.IPV6);
      if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
         inDetailsList.add(inDetails);
      }

      if (includeCSData) {
         inDetails = search(search, Indicators.CS_IPV6);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(IndicatorDetails.CS_INDICATOR_DETAILS);
         }
      }

      if (includeCertInData) {
         inDetails = search(search, Indicators.CERT_IN_IPV6);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }

         inDetails = search(search, Indicators.NCIIPC_IPV6);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }
      }

      if (includeRBIData) {
         inDetails = search(search, Indicators.RBI_IPV6);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }
      }

      if (includeZohoData) {
         inDetails = search(search, Indicators.ZOHO_IPV6);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }
      }

      return inDetailsList;
   }

   public static List<IndicatorDetails> searchDomainInAgent(String search) throws TIPAgentException, WAFAgentException {
      List<IndicatorDetails> inDetailsList = new ArrayList<>(4);
      IndicatorDetails inDetails = search(search, Indicators.DOMAIN);
      if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
         inDetailsList.add(inDetails);
      }

      if (includeCSData) {
         inDetails = search(search, Indicators.CS_DOMAIN);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(IndicatorDetails.CS_INDICATOR_DETAILS);
         }
      }

      if (includeCertInData) {
         inDetails = search(search, Indicators.CERT_IN_DOMAIN);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }

         inDetails = search(search, Indicators.NCIIPC_DOMAIN);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }
      }

      if (includeRBIData) {
         inDetails = search(search, Indicators.RBI_DOMAIN);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }
      }

      if (includeZohoData) {
         inDetails = search(search, Indicators.ZOHO_DOMAIN);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }
      }

      return inDetailsList;
   }

   public static List<IndicatorDetails> searchUrlInAgent(String search) throws TIPAgentException, WAFAgentException {
      List<IndicatorDetails> inDetailsList = new ArrayList<>(4);
      IndicatorDetails inDetails = search(search, Indicators.URL);
      if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
         inDetailsList.add(inDetails);
      }

      if (includeCSData) {
         inDetails = search(search, Indicators.CS_URL);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(IndicatorDetails.CS_INDICATOR_DETAILS);
         }
      }

      if (includeCertInData) {
         inDetails = search(search, Indicators.CERT_IN_URL);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }

         inDetails = search(search, Indicators.NCIIPC_URL);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }
      }

      if (includeRBIData) {
         inDetails = search(search, Indicators.RBI_URL);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }
      }

      if (includeZohoData) {
         inDetails = search(search, Indicators.ZOHO_URL);
         if (inDetails != IndicatorDetails.EMPTY_INDICATOR_DETAILS) {
            inDetailsList.add(inDetails);
         }
      }

      return inDetailsList;
   }

   public static boolean isIndicatorInitialized(Indicators ind) {
      return TIPAgentManager.isIndicatorInitialised(ind);
   }

   public static IndicatorDetails searchIP(String search) throws TIPAgentException, WAFAgentException {
      if (IPUtil.isValidIPv4(search)) {
         return IPUtil.isPrivateIP(search) ? IndicatorDetails.EMPTY_INDICATOR_DETAILS : searchIPv4(search);
      } else if (IPUtil.isValidIPv6(search)) {
         return searchIPv6(search);
      } else {
         throw new TIPAgentException(TIPAgentException.TIPAgentErrorCode.INVALID_IP_ADDRESS.getMessage());
      }
   }

   public static boolean isIndicatorPresentForCategory(String indicatorValue, IndicatorCategory type, Indicators indicator) throws TIPAgentException, WAFAgentException {
      if (!isIndicatorInitialized(indicator)) {
         return false;
      } else {
         IndicatorDetails detail = null;
         switch (indicator) {
            case IPV4:
            case TOR_IPV4:
            case CS_IPV4:
            case IPV6:
            case TOR_IPV6:
            case CS_IPV6:
            case CERT_IN_IPV4:
            case CERT_IN_IPV6:
            case NCIIPC_IPV4:
            case NCIIPC_IPV6:
            case RBI_IPV4:
            case RBI_IPV6:
            case ZOHO_IPV4:
            case ZOHO_IPV6:
               detail = searchIP(indicatorValue);
               break;
            case DOMAIN:
            case CS_DOMAIN:
            case CERT_IN_DOMAIN:
            case NCIIPC_DOMAIN:
            case RBI_DOMAIN:
            case ZOHO_DOMAIN:
               detail = searchDomain(indicatorValue);
               break;
            case URL:
            case CS_URL:
            case CERT_IN_URL:
            case NCIIPC_URL:
            case RBI_URL:
            case ZOHO_URL:
               detail = searchUrl(indicatorValue);
               break;
            default:
               return false;
         }

         if (detail != null) {
            List<IndicatorCategory> category = detail.getIndicatorCategories();
            if (category != null) {
               return category.contains(type);
            }
         }

         return false;
      }
   }

   private static IndicatorDetails searchIPv4(String search) throws TIPAgentException, WAFAgentException {
      IndicatorDetails inDetails = searchIPv4InTIP(search);
      if (includeCSData) {
         inDetails = searchIPv4InCS(search, inDetails);
      }

      if (includeCertInData) {
         inDetails = searchBinaryFile(search, Indicators.CERT_IN_IPV4, inDetails);
         inDetails = searchBinaryFile(search, Indicators.NCIIPC_IPV4, inDetails);
      }

      if (includeRBIData) {
         inDetails = searchBinaryFile(search, Indicators.RBI_IPV4, inDetails);
      }

      if (includeZohoData) {
         inDetails = searchBinaryFile(search, Indicators.ZOHO_IPV4, inDetails);
      }

      return inDetails;
   }

   private static IndicatorDetails searchBinaryFile(String search, Indicators indType, IndicatorDetails inDetails) throws TIPAgentException, WAFAgentException {
      try {
         IndicatorDetails certInDetails = search(search, indType);
         return inDetails.getConfidenceScore() < certInDetails.getConfidenceScore() ? certInDetails : inDetails;
      } catch (TIPAgentException var4) {
         if (!var4.getMessage().contains(TIPAgentException.TIPAgentErrorCode.FILE_NOT_INITIALISED.getMessage())
            && !var4.getMessage().contains(TIPAgentException.TIPAgentErrorCode.INDICATOR_NOT_READY.getMessage())) {
            throw var4;
         } else {
            return inDetails;
         }
      }
   }

   private static IndicatorDetails searchIPv4InTIP(String search) throws TIPAgentException, WAFAgentException {
      return search(search, Indicators.IPV4);
   }

   private static IndicatorDetails searchIPv4InCS(String search, IndicatorDetails inDetails) throws WAFAgentException, TIPAgentException {
      try {
         return searchBitMap(search, Indicators.CS_IPV4) && inDetails.getConfidenceScore() < 90 ? IndicatorDetails.CS_INDICATOR_DETAILS : inDetails;
      } catch (TIPAgentException var3) {
         if (!var3.getMessage().contains(TIPAgentException.TIPAgentErrorCode.FILE_NOT_INITIALISED.getMessage())
            && !var3.getMessage().contains(TIPAgentException.TIPAgentErrorCode.INDICATOR_NOT_READY.getMessage())) {
            throw var3;
         } else {
            return inDetails;
         }
      }
   }

   private static IndicatorDetails searchIPv6(String search) throws TIPAgentException, WAFAgentException {
      IndicatorDetails inDetails = searchIPv6InTIP(search);
      if (includeCSData) {
         inDetails = searchBinaryFile(search, Indicators.CS_IPV6, inDetails);
      }

      if (includeCertInData) {
         inDetails = searchBinaryFile(search, Indicators.CERT_IN_IPV6, inDetails);
         inDetails = searchBinaryFile(search, Indicators.NCIIPC_IPV6, inDetails);
      }

      if (includeRBIData) {
         inDetails = searchBinaryFile(search, Indicators.RBI_IPV6, inDetails);
      }

      if (includeZohoData) {
         inDetails = searchBinaryFile(search, Indicators.ZOHO_IPV6, inDetails);
      }

      return inDetails;
   }

   private static IndicatorDetails searchIPv6InTIP(String search) throws WAFAgentException, TIPAgentException {
      return search(search, Indicators.IPV6);
   }

   public static IndicatorDetails searchDomain(String search) throws TIPAgentException, WAFAgentException {
      IndicatorDetails inDetails = searchDomainInTIP(search);
      if (includeCSData) {
         inDetails = searchBinaryFile(search, Indicators.CS_DOMAIN, inDetails);
      }

      if (includeCertInData) {
         inDetails = searchBinaryFile(search, Indicators.CERT_IN_DOMAIN, inDetails);
         inDetails = searchBinaryFile(search, Indicators.NCIIPC_DOMAIN, inDetails);
      }

      if (includeRBIData) {
         inDetails = searchBinaryFile(search, Indicators.RBI_DOMAIN, inDetails);
      }

      if (includeZohoData) {
         inDetails = searchBinaryFile(search, Indicators.ZOHO_DOMAIN, inDetails);
      }

      return inDetails;
   }

   private static IndicatorDetails searchDomainInTIP(String search) throws TIPAgentException, WAFAgentException {
      return search(search, Indicators.DOMAIN);
   }

   public static IndicatorDetails searchUrl(String search) throws TIPAgentException, WAFAgentException {
      IndicatorDetails inDetails = searchUrlInTIP(search);
      if (includeCSData) {
         inDetails = searchBinaryFile(search, Indicators.CS_URL, inDetails);
      }

      if (includeCertInData) {
         inDetails = searchBinaryFile(search, Indicators.CERT_IN_URL, inDetails);
         inDetails = searchBinaryFile(search, Indicators.NCIIPC_URL, inDetails);
      }

      if (includeRBIData) {
         inDetails = searchBinaryFile(search, Indicators.RBI_URL, inDetails);
      }

      if (includeZohoData) {
         inDetails = searchBinaryFile(search, Indicators.ZOHO_URL, inDetails);
      }

      return inDetails;
   }

   private static IndicatorDetails searchUrlInTIP(String search) throws TIPAgentException, WAFAgentException {
      return search(search, Indicators.URL);
   }

   public static boolean searchTorIP(String search) throws TIPAgentException, WAFAgentException {
      if (IPUtil.isValidIPv4(search)) {
         return IPUtil.isPrivateIP(search) ? false : searchTorIPv4(search);
      } else if (IPUtil.isValidIPv6(search)) {
         return searchTorIPv6(search);
      } else {
         throw new TIPAgentException(TIPAgentException.TIPAgentErrorCode.INVALID_IP_ADDRESS.getMessage());
      }
   }

   private static boolean searchTorIPv4(String search) throws WAFAgentException, TIPAgentException {
      return searchBitMap(search, Indicators.TOR_IPV4);
   }

   private static boolean searchTorIPv6(String search) throws TIPAgentException, WAFAgentException {
      return isIndicatorPresent(search, Indicators.TOR_IPV6);
   }

   private static IndicatorDetails search(String search, Indicators ind) throws TIPAgentException, WAFAgentException {
      BufferReader br = TIPAgentManager.getBufferReader(ind);
      if (br == null) {
         TIPAgentManager.addIndicator(ind);
         br = TIPAgentManager.getBufferReader(ind);
      }

      return SearchIndicator.search(br, ind, search);
   }

   private static boolean isIndicatorPresent(String search, Indicators ind) throws TIPAgentException, WAFAgentException {
      return search(search, ind) != IndicatorDetails.EMPTY_INDICATOR_DETAILS;
   }

   private static boolean searchBitMap(String search, Indicators ind) throws TIPAgentException, WAFAgentException {
      Roaring64NavigableMap br = TIPAgentManager.getIndicatorBitMap(ind);
      if (br == null) {
         TIPAgentManager.addIndicator(ind);
         br = TIPAgentManager.getIndicatorBitMap(ind);
      }

      return SearchIndicator.isIPv4Present(search, br);
   }
}
