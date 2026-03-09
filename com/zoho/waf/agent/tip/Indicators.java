package com.zoho.waf.agent.tip;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;

public enum Indicators {
   IPV4("IPV4", 4, 2),
   IPV6("IPV6", 16, 2),
   DOMAIN("DOMAIN", 16, 2),
   URL("URL", 16, 2),
   TOR_IPV4("TOR_IPV4", 4, 0),
   TOR_IPV6("TOR_IPV6", 16, 0),
   CS_IPV4("CS_IPV4", 4, 1),
   CS_IPV6("CS_IPV6", 16, 1),
   CS_DOMAIN("CS_DOMAIN", 16, 1),
   CS_URL("CS_URL", 16, 1),
   CERT_IN_IPV4("CERT_IN_IPV4", 8, 2),
   CERT_IN_IPV6("CERT_IN_IPV6", 16, 2),
   CERT_IN_DOMAIN("CERT_IN_DOMAIN", 16, 2),
   CERT_IN_URL("CERT_IN_URL", 16, 2),
   NCIIPC_IPV4("NCIIPC_IPV4", 4, 2),
   NCIIPC_IPV6("NCIIPC_IPV6", 16, 2),
   NCIIPC_DOMAIN("NCIIPC_DOMAIN", 16, 2),
   NCIIPC_URL("NCIIPC_URL", 16, 2),
   RBI_IPV4("RBI_IPV4", 4, 2),
   RBI_IPV6("RBI_IPV6", 16, 2),
   RBI_DOMAIN("RBI_DOMAIN", 16, 2),
   RBI_URL("RBI_URL", 16, 2),
   ZOHO_IPV4("ZOHO_IPV4", 4, 2),
   ZOHO_IPV6("ZOHO_IPV6", 16, 2),
   ZOHO_DOMAIN("ZOHO_DOMAIN", 16, 2),
   ZOHO_URL("ZOHO_URL", 16, 2);

   private final int size;
   private final String indicatorType;
   private final int numberOfMeta;

   private Indicators(String indicatorType, int size, int metaCount) {
      this.indicatorType = indicatorType;
      this.size = size;
      this.numberOfMeta = metaCount;
   }

   public int getIndicatorSize() {
      return this.size;
   }

   public String getIndicatorType() {
      return this.indicatorType;
   }

   public byte[] getIndicatorInBytes(String indicator) {
      switch (this) {
         case IPV4:
         case CS_IPV4:
         case NCIIPC_IPV4:
         case RBI_IPV4:
         case ZOHO_IPV4:
            return TipAgentUtil.getIPv4AsByteArray(indicator);
         case CERT_IN_IPV4:
            return TipAgentUtil.getIPLongAsByteArray(indicator);
         case IPV6:
         case TOR_IPV6:
         case CERT_IN_IPV6:
         case NCIIPC_IPV6:
         case CS_IPV6:
         case RBI_IPV6:
         case ZOHO_IPV6:
            return TipAgentUtil.getIPv6AsByteArray(indicator);
         case DOMAIN:
         case URL:
         case CS_DOMAIN:
         case CS_URL:
         case CERT_IN_DOMAIN:
         case CERT_IN_URL:
         case NCIIPC_DOMAIN:
         case NCIIPC_URL:
         case RBI_DOMAIN:
         case RBI_URL:
         case ZOHO_DOMAIN:
         case ZOHO_URL:
            return TipAgentUtil.getXXHashAsByteArray(indicator);
         default:
            return null;
      }
   }

   public byte[] getIndicatorInBytes(long indicator) {
      switch (this) {
         case CERT_IN_IPV6:
         case CS_IPV6:
         case CS_DOMAIN:
         case CS_URL:
         case CERT_IN_DOMAIN:
         case CERT_IN_URL:
            return TipAgentUtil.getByteArrayFromLong(indicator);
         case NCIIPC_IPV6:
         case RBI_IPV6:
         case ZOHO_IPV6:
         case DOMAIN:
         case URL:
         default:
            return null;
      }
   }

   public byte getIndicatorCategoryAsByte(List<Integer> type) {
      BitSet bit = new BitSet(8);

      for (Integer i : type) {
         bit.set(i);
      }

      return bit.toByteArray()[0];
   }

   public byte getConfScoreAsByte(int confidenceScore) {
      return (byte)confidenceScore;
   }

   public boolean containsMeta() {
      return this.numberOfMeta > 0;
   }

   public int getNumberOfMeta() {
      return this.numberOfMeta;
   }

   public static List<Indicators> getTIPIndicators() {
      return Arrays.asList(IPV4, IPV6, DOMAIN, URL, TOR_IPV4, TOR_IPV6);
   }

   public static List<Indicators> getCSIndicators() {
      return Arrays.asList(CS_IPV4, CS_IPV6, CS_DOMAIN, CS_URL);
   }

   public static List<Indicators> getCertInIndicators() {
      return Arrays.asList(CERT_IN_IPV4, CERT_IN_IPV6, CERT_IN_DOMAIN, CERT_IN_URL, NCIIPC_IPV4, NCIIPC_IPV6, NCIIPC_DOMAIN, NCIIPC_URL);
   }

   public static List<Indicators> getRBIIndicators() {
      return Arrays.asList(RBI_IPV4, RBI_IPV6, RBI_DOMAIN, RBI_URL);
   }

   public static List<Indicators> getZohoIndicators() {
      return Arrays.asList(ZOHO_IPV4, ZOHO_IPV6, ZOHO_DOMAIN, ZOHO_URL);
   }

   public static List<Indicators> getTIPAndCSIndicators() {
      List<Indicators> indicators = new ArrayList<>();
      indicators.addAll(getTIPIndicators());
      indicators.addAll(getCSIndicators());
      return indicators;
   }

   public static List<Indicators> getIndicators() {
      return Arrays.asList(values());
   }

   // $VF: synthetic method
   private static Indicators[] $values() {
      return new Indicators[]{
         IPV4,
         IPV6,
         DOMAIN,
         URL,
         TOR_IPV4,
         TOR_IPV6,
         CS_IPV4,
         CS_IPV6,
         CS_DOMAIN,
         CS_URL,
         CERT_IN_IPV4,
         CERT_IN_IPV6,
         CERT_IN_DOMAIN,
         CERT_IN_URL,
         NCIIPC_IPV4,
         NCIIPC_IPV6,
         NCIIPC_DOMAIN,
         NCIIPC_URL,
         RBI_IPV4,
         RBI_IPV6,
         RBI_DOMAIN,
         RBI_URL,
         ZOHO_IPV4,
         ZOHO_IPV6,
         ZOHO_DOMAIN,
         ZOHO_URL
      };
   }
}
