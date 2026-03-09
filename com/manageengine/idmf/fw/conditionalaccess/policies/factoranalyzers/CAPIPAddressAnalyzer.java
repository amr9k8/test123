package com.manageengine.idmf.fw.conditionalaccess.policies.factoranalyzers;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.ConditionalAccessRequestWrapper;
import com.manageengine.idmf.fw.util.IPAddressMatcher;
import java.net.InetAddress;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class CAPIPAddressAnalyzer implements CAPFactorAnalyzerInterface {
   private static Logger logger = Logger.getLogger(CAPIPAddressAnalyzer.class.getName());
   private Integer factorTagId;

   public CAPIPAddressAnalyzer(Integer factorTagId) {
      this.factorTagId = factorTagId;
   }

   @Override
   public JSONObject getConfigurationDetails() {
      return null;
   }

   @Override
   public JSONObject getConditionDetails() {
      try {
         Criteria criteria = new Criteria(new Column("IDMFConditionalAccessFactorsConfiguration", "FACTOR_TAG_ID"), this.factorTagId, 0);
         DataObject dob = CommonUtil.getPersistenceLite().get("IDMFConditionalAccessFactorsConfiguration", criteria);
         Row row = dob.getFirstRow("IDMFConditionalAccessFactorsConfiguration");
         if (row != null) {
            JSONObject conditionaDetails = new JSONObject();
            conditionaDetails.put("FACTOR_VALUES", new JSONObject((String)row.get("FACTOR_VALUES")));
            return conditionaDetails;
         }
      } catch (Exception var5) {
         logger.log(Level.WARNING, "Exception", (Throwable)var5);
      }

      return null;
   }

   @Override
   public Object createCondition(DataObject dataObject, JSONObject details) throws DataAccessException {
      Row row = new Row("IDMFConditionalAccessFactorsConfiguration");
      row.set("FACTOR_VALUES", details.toString());
      dataObject.addRow(row);
      return row.get("FACTOR_TAG_ID");
   }

   @Override
   public boolean isMatches() {
      try {
         JSONObject configDetails = this.getConditionDetails();
         if (configDetails != null) {
            JSONObject ipDetails = configDetails.getJSONObject("FACTOR_VALUES");
            boolean isStaticIPEnabled = ipDetails.optBoolean(CAPIPAddressAnalyzer.IP_CONSTANTS.IS_STATIC_IP_ENABLED.toString());
            JSONObject staticIPDetails = isStaticIPEnabled
               ? ipDetails.optJSONObject(CAPIPAddressAnalyzer.IP_CONSTANTS.STATIC_IP_DETAILS.toString())
               : new JSONObject();
            boolean staticIPTrust = staticIPDetails.optBoolean(CAPIPAddressAnalyzer.IP_CONSTANTS.IS_TRUSTED.toString());
            boolean isProxyEnabled = ipDetails.optBoolean(CAPIPAddressAnalyzer.IP_CONSTANTS.IS_PROXY_ENABLED.toString());
            boolean isVPNEnabled = ipDetails.optBoolean(CAPIPAddressAnalyzer.IP_CONSTANTS.IS_VPN_ENABLED.toString());
            String[] proxyIPs = ipDetails.optString(CAPIPAddressAnalyzer.IP_CONSTANTS.PROXY_SERVERS.toString()).split(",");
            String[] vpnIPs = ipDetails.optString(CAPIPAddressAnalyzer.IP_CONSTANTS.VPN_SERVERS.toString()).split(",");
            JSONArray ipRanges = staticIPDetails.optJSONArray(CAPIPAddressAnalyzer.IP_CONSTANTS.IP_RANGES.toString());
            String[] individualIPs = staticIPDetails.optString(CAPIPAddressAnalyzer.IP_CONSTANTS.IP_PATTERNS.toString()).split(",");
            ConditionalAccessRequestWrapper parsedRequest = CAPUtil.getParsedRequest();
            InetAddress inetAddress = parsedRequest.getRemoteAddress();
            if (isProxyEnabled && isStaticIPEnabled) {
               inetAddress = parsedRequest.getRemoteAddress(proxyIPs);
            }

            IPAddressMatcher matcher = IPAddressMatcher.getMatcherByAddress(inetAddress);
            return isStaticIPEnabled && staticIPTrust == (matcher.matches(individualIPs) || this.matchesIPRange(ipRanges, matcher))
               || isVPNEnabled && matcher.matches(vpnIPs)
               || isProxyEnabled && (!isStaticIPEnabled || !parsedRequest.isCustomIPHeaderConfigured()) && matcher.matches(proxyIPs);
         }
      } catch (Exception var15) {
         logger.log(Level.WARNING, "Exception", (Throwable)var15);
      }

      return false;
   }

   @Override
   public Integer getFactorTagId() {
      return this.factorTagId;
   }

   private boolean matchesIPRange(JSONArray ipRangesArray, IPAddressMatcher matcher) {
      try {
         if (ipRangesArray != null) {
            for (int i = 0; i < ipRangesArray.length(); i++) {
               JSONObject ipRange = (JSONObject)ipRangesArray.get(i);
               String rangeStart = ipRange.optString(CAPIPAddressAnalyzer.IP_CONSTANTS.RANGE_START.toString());
               String rangeEnd = ipRange.optString(CAPIPAddressAnalyzer.IP_CONSTANTS.RANGE_END.toString());
               if (matcher.matchesIPRange(rangeStart, rangeEnd)) {
                  return true;
               }
            }
         }
      } catch (Exception var7) {
         logger.log(Level.WARNING, "Exception", (Throwable)var7);
      }

      return false;
   }

   @Override
   public void setUsageStatisticsData(Properties usageProp) {
      JSONObject conditionDetails = this.getConditionDetails();
      if (conditionDetails != null) {
         JSONObject ipDetails = conditionDetails.getJSONObject("FACTOR_VALUES");
         usageProp.put("STATIC_IP_ENABLED", ipDetails.optBoolean(CAPIPAddressAnalyzer.IP_CONSTANTS.IS_STATIC_IP_ENABLED.toString()));
         usageProp.put("PROXY_IP_ENABLED", ipDetails.optBoolean(CAPIPAddressAnalyzer.IP_CONSTANTS.IS_PROXY_ENABLED.toString()));
         usageProp.put("VPN_IP_ENABLED", ipDetails.optBoolean(CAPIPAddressAnalyzer.IP_CONSTANTS.IS_VPN_ENABLED.toString()));
      }
   }

   private static enum IP_CONSTANTS {
      IS_STATIC_IP_ENABLED,
      STATIC_IP_DETAILS,
      IP_RANGES,
      RANGE_START,
      RANGE_END,
      IP_PATTERNS,
      IS_TRUSTED,
      IS_PROXY_ENABLED,
      PROXY_SERVERS,
      IS_VPN_ENABLED,
      VPN_SERVERS;
   }
}
