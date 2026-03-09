package com.manageengine.ads.fw.common.threat.data.processor;

import com.manageengine.ads.fw.common.threat.Configuration;
import com.manageengine.ads.fw.common.threat.Versioning;
import com.manageengine.ads.fw.common.threat.data.DataStore;
import com.manageengine.ads.fw.common.threat.data.ThreatSourceData;
import com.manageengine.ads.fw.common.threat.data.ThreatStore;
import com.manageengine.ads.fw.common.util.IPAddressFormat;
import com.manageengine.ads.fw.common.util.SubnetUtils;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ThreatAnalyticsIntermediateProcessor {
   private static final Logger LOGGER = Logger.getLogger(ThreatAnalyticsIntermediateProcessor.class.getName());
   ThreatStore<String, Long, Long> threatStore;
   DataStore dataStore;
   private static final HashMap<Integer, Long> POWERS = new HashMap<>();

   public ThreatAnalyticsIntermediateProcessor(ThreatStore<String, Long, Long> threatStore, DataStore dataStore) {
      this.threatStore = threatStore;
      this.dataStore = dataStore;
   }

   public JSONArray processUpdateInputStream(InputStream inputStream, JSONArray fileMetaData, Long fullVersion, boolean isInMemoryUpdate) throws Exception {
      String treeNameIP = Versioning.getThreatAnalyticsTreeName(fullVersion, Configuration.MapDBMapName.IP);
      String treeNameIPRange = Versioning.getThreatAnalyticsTreeName(fullVersion, Configuration.MapDBMapName.IP_RANGE);
      String treeNameUrl = Versioning.getThreatAnalyticsTreeName(fullVersion, Configuration.MapDBMapName.URLHASH);
      int batchSize = 100;
      Map<Long, ThreatSourceData> ipSources = new HashMap<>();
      Map<String, ThreatSourceData> urlSources = new HashMap<>();
      String recordLine = null;

      try (BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(inputStream))) {
         recordLine = bufferedReader.readLine();
         JSONArray columnHeaders = fileMetaData == null ? new JSONArray(recordLine) : fileMetaData;
         int reputationIndex = -1;
         int categoriesIndex = -1;
         int cidrIndex = -1;
         int ipUrlhashIndex = -1;
         JSONObject categoryMappings = null;
         HashMap<Integer, String> categoryMasks = new HashMap<>();
         int numberOfColumns = columnHeaders.length();

         for (int i = 0; i < numberOfColumns; i++) {
            JSONObject columnHeader = columnHeaders.getJSONObject(i);
            String columnName = columnHeader.getString("_NAME");
            switch (columnName) {
               case "IP":
               case "URLHASH":
                  ipUrlhashIndex = i;
                  break;
               case "REPUTATION":
                  reputationIndex = i;
                  break;
               case "CATEGORIES":
                  categoriesIndex = i;
                  categoryMappings = columnHeader.optJSONObject("_MAPPINGS");
                  JSONObject categoryMasksJO = columnHeader.optJSONObject("_MASKS");
                  if (categoryMasksJO != null) {
                     Iterator<?> keys = categoryMasksJO.keys();

                     while (keys.hasNext()) {
                        String key = (String)keys.next();
                        categoryMasks.put(Integer.valueOf(key), categoryMasksJO.getString(key));
                     }
                  }
                  break;
               case "CIDR":
                  cidrIndex = i;
            }
         }

         if (ipUrlhashIndex != -1 && reputationIndex != -1 && categoriesIndex != -1) {
            String fileType = columnHeaders.getJSONObject(0).getString("_NAME");
            recordLine = isMetaDataLine(recordLine) ? bufferedReader.readLine() : recordLine;

            while (recordLine != null) {
               int categoryLimit = 8;
               if (isValidRecord(fileType, recordLine)) {
                  String[] recordValues = recordLine.split("\t");
                  ThreatSourceData threatSourceData = new ThreatSourceData();
                  switch (fileType) {
                     case "IP":
                        long ipValue = Long.parseLong(recordValues[ipUrlhashIndex]);
                        IPAddressFormat ipAddress = new IPAddressFormat(ipValue);
                        SubnetUtils subnetUtils = new SubnetUtils(ipAddress.getDottedNotation() + "/" + recordValues[cidrIndex]);
                        subnetUtils.setInclusiveHostCount(true);
                        SubnetUtils.SubnetInfo subnetInfo = subnetUtils.getInfo();
                        if (isInMemoryUpdate) {
                           this.threatStore
                              .put(treeNameIPRange, subnetInfo.asInteger(subnetInfo.getLowAddress()), subnetInfo.asInteger(subnetInfo.getHighAddress()));
                        } else {
                           if (recordValues.length > reputationIndex) {
                              threatSourceData.setReputation(Integer.parseInt(recordValues[reputationIndex]));
                           }

                           JSONArray categories = new JSONArray();
                           if (categoryMappings != null) {
                              String[] categoryKeys = recordValues[categoriesIndex].split(",");

                              for (String categoryKey : categoryKeys) {
                                 Object categoryMappingValue = categoryMappings.opt(categoryKey);
                                 if (--categoryLimit > 0 && categoryMappingValue != null) {
                                    categories.put(categoryMappingValue);
                                 }
                              }
                           } else if (!categoryMasks.isEmpty()) {
                              int categoryKeyx = Integer.parseInt(recordValues[categoriesIndex]);

                              for (Integer mask : categoryMasks.keySet()) {
                                 if (--categoryLimit > 0 && (twoPower(mask) & categoryKeyx) != 0L) {
                                    categories.put(categoryMasks.get(mask));
                                 }
                              }
                           }

                           threatSourceData.setCategories(categories);
                           IPAddressFormat ipAddressFormat = new IPAddressFormat(subnetInfo.getLowAddress());
                           ipSources.put(ipAddressFormat.getDecimal(), threatSourceData);
                           if (ipSources.size() >= 100) {
                              this.dataStore.putIPThreatSourceData(treeNameIP, ipSources);
                              ipSources.clear();
                           }

                           this.threatStore
                              .put(treeNameIPRange, subnetInfo.asInteger(subnetInfo.getLowAddress()), subnetInfo.asInteger(subnetInfo.getHighAddress()));
                        }
                        break;
                     case "URLHASH":
                        if (recordValues.length > reputationIndex) {
                           threatSourceData.setReputation(Integer.parseInt(recordValues[reputationIndex]));
                        }

                        JSONArray categories1 = new JSONArray();
                        if (categoryMappings != null) {
                           String[] categoryKeys1 = recordValues[categoriesIndex].split(",");

                           for (String categoryKeyx : categoryKeys1) {
                              Object categoryMappingValue = categoryMappings.opt(categoryKeyx);
                              if (--categoryLimit > 0 && categoryMappingValue != null) {
                                 categories1.put(categoryMappingValue);
                              }
                           }
                        } else if (!categoryMasks.isEmpty()) {
                           int categoryKeyxx = Integer.parseInt(recordValues[categoriesIndex]);

                           for (Integer maskx : categoryMasks.keySet()) {
                              if (--categoryLimit > 0 && (twoPower(maskx) & categoryKeyxx) != 0L) {
                                 categories1.put(categoryMasks.get(maskx));
                              }
                           }
                        }

                        threatSourceData.setCategories(categories1);
                        urlSources.put(recordValues[ipUrlhashIndex], threatSourceData);
                        if (urlSources.size() >= 100) {
                           this.dataStore.putURLThreatSourceData(treeNameUrl, urlSources);
                           urlSources.clear();
                        }
                        break;
                     default:
                        throw new Exception();
                  }

                  recordLine = bufferedReader.readLine();
               } else {
                  recordLine = bufferedReader.readLine();
               }
            }

            return columnHeaders;
         } else {
            throw new Exception();
         }
      } catch (Exception var60) {
         LOGGER.log(Level.SEVERE, "Exception: recordLine = {0}", new String[]{recordLine});
         throw var60;
      } finally {
         if (ipSources.size() > 0) {
            this.dataStore.putIPThreatSourceData(treeNameIP, ipSources);
            ipSources.clear();
         }

         if (urlSources.size() > 0) {
            this.dataStore.putURLThreatSourceData(treeNameUrl, urlSources);
            urlSources.clear();
         }
      }
   }

   private static long twoPower(int power) {
      if (!POWERS.containsKey(power)) {
         POWERS.put(power, (long)Math.pow(2.0, power));
      }

      return POWERS.get(power);
   }

   private static boolean isMetaDataLine(String line) {
      return line.trim().charAt(0) == '[' && line.trim().charAt(line.trim().length() - 1) == ']';
   }

   private static boolean isValidRecord(String fileType, String recordLine) {
      try {
         String[] recordValues = recordLine.split("\t");
         switch (fileType) {
            case "IP":
               return recordValues.length == 4 && Long.parseLong(recordValues[0]) != -1L && Long.parseLong(recordValues[3]) != -1L;
            case "URLHASH":
               return recordValues.length == 3 && recordValues[0].length() >= 32 && Long.parseLong(recordValues[2]) != -1L;
            default:
               return false;
         }
      } catch (Exception var5) {
         return false;
      }
   }
}
