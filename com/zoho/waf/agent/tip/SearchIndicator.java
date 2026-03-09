package com.zoho.waf.agent.tip;

import com.zoho.waf.util.IPUtil;
import java.util.List;
import org.roaringbitmap.longlong.Roaring64NavigableMap;

public class SearchIndicator {
   public static IndicatorDetails search(BufferReader br, Indicators ind, String search) throws TIPAgentException {
      if (br != null) {
         List<Byte> types = searchIndicators(br, ind, search);
         if (types.isEmpty()) {
            return IndicatorDetails.EMPTY_INDICATOR_DETAILS;
         } else if (ind.getIndicatorType().startsWith("CERT")) {
            return new IndicatorDetails(types.get(1), IndicatorCategory.MALICIOUS, "CERT-IN");
         } else if (ind.getIndicatorType().startsWith("NCIIPC")) {
            return new IndicatorDetails(types.get(1), IndicatorCategory.MALICIOUS, "NCIIPC");
         } else if (ind.getIndicatorType().startsWith("CS_")) {
            return IndicatorDetails.CS_INDICATOR_DETAILS;
         } else if (ind.getIndicatorType().startsWith("RBI_")) {
            return new IndicatorDetails(types.get(1), IndicatorCategory.MALICIOUS, "RBI");
         } else {
            return ind.getIndicatorType().startsWith("ZOHO_")
               ? new IndicatorDetails(types.get(1), IndicatorCategory.MALICIOUS, "ZOHO")
               : new IndicatorDetails(types);
         }
      } else {
         throw new TIPAgentException(TIPAgentException.TIPAgentErrorCode.FILE_NOT_INITIALISED.getMessage());
      }
   }

   private static List<Byte> searchIndicators(BufferReader br, Indicators ind, String search) {
      byte[] bytes = ind.getIndicatorInBytes(search);
      return br.search(bytes);
   }

   public static boolean isIPv4Present(String search, Roaring64NavigableMap bm) {
      return bm.contains(IPUtil.ipToLong(search));
   }
}
