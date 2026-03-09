package com.manageengine.ads.fw.logparser.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.ADSCache;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Iterator;
import org.apache.commons.lang3.math.NumberUtils;

public class ParserFormatUtil {
   private static final Persistence PERSISTENCE = CommonUtil.getPersistence();
   private static ADSCache<Long, String> formatIdNameCache = new ADSCache<>();
   private static ADSCache<Long, Long> formatReportIdCache = new ADSCache<>();
   private static ADSCache<Long, String> formatIdReportName = new ADSCache<>();
   public static final long UNSUPPORTED_FORMAT = -4L;
   private static ADSCache<Long, String> formatIdPrefixCache = new ADSCache<>();
   private static ADSCache<Long, String> formatIdSuffixCache = new ADSCache<>();

   public static long getFormatId(String formatName) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("ADSLogParserFormats", "FORMAT_NAME"), formatName, 0);
      DataObject dataObject = PERSISTENCE.get("ADSLogParserFormats", criteria);
      Iterator resultIterator = dataObject.getRows("ADSLogParserFormats");
      if (resultIterator.hasNext()) {
         Row resultRow = (Row)resultIterator.next();
         Long formatId = Long.parseLong(resultRow.get("FORMAT_ID").toString());
         String formatDisplayName = (String)resultRow.get("FORMAT_DESC");
         formatIdNameCache.put(formatId, formatDisplayName);
         return formatId;
      } else {
         return -4L;
      }
   }

   public static String getFormatName(Long formatId) throws DataAccessException, NullPointerException {
      if (formatIdNameCache.containsKey(formatId) && formatIdNameCache.get(formatId) != null) {
         return formatIdNameCache.get(formatId);
      } else {
         Criteria criteria = new Criteria(Column.getColumn("ADSLogParserFormats", "FORMAT_ID"), formatId, 0);
         DataObject dataObject = PERSISTENCE.get("ADSLogParserFormats", criteria);
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("ADSLogParserFormats");
            if (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               String formatName = (String)row.get("FORMAT_DESC");
               if (formatName != null) {
                  formatIdNameCache.put(formatId, formatName);
               }

               return formatName;
            }
         }

         return null;
      }
   }

   public static long getReportID(Long formatID) throws DataAccessException {
      if (formatReportIdCache.containsKey(formatID) && formatReportIdCache.get(formatID) != null && formatReportIdCache.get(formatID) > 0L) {
         return formatReportIdCache.get(formatID);
      } else {
         long reportId = getReportID(getReportName(formatID));
         formatReportIdCache.put(formatID, reportId);
         return reportId;
      }
   }

   public static long getReportID(String formatName) throws DataAccessException {
      long reportId = -1L;
      Criteria formatNameCriteria = new Criteria(Column.getColumn("ADSLogFormatDetails", "FORMAT_NAME"), formatName, 0);
      DataObject formatDetailsDataObject = PERSISTENCE.get("ADSLogFormatDetails", formatNameCriteria);
      if (!formatDetailsDataObject.isEmpty()) {
         Iterator formatDetailsIterator = formatDetailsDataObject.getRows("ADSLogFormatDetails");
         if (formatDetailsIterator.hasNext()) {
            Row formatDetailsRow = (Row)formatDetailsIterator.next();
            reportId = NumberUtils.toLong(String.valueOf(formatDetailsRow.get("FORMAT_ID")), -1L);
         }
      }

      return reportId;
   }

   public static String getReportName(long formatId) throws DataAccessException {
      if (formatIdReportName.containsKey(formatId) && formatIdReportName.get(formatId) != null) {
         return formatIdReportName.get(formatId);
      } else {
         Criteria criteria = new Criteria(Column.getColumn("ADSLogParserFormats", "FORMAT_ID"), formatId, 0);
         DataObject dataObject = PERSISTENCE.get("ADSLogParserFormats", criteria);
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("ADSLogParserFormats");
            if (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               String formatName = (String)row.get("FORMAT_NAME");
               if (formatName != null) {
                  formatIdReportName.put(formatId, formatName);
               }

               return formatName;
            }
         }

         return "unsupported_apps";
      }
   }

   public static String getFormatLogPrefix(long logFormatId) throws DataAccessException {
      if (formatIdPrefixCache.containsKey(logFormatId) && formatIdPrefixCache.get(logFormatId) != null) {
         return formatIdPrefixCache.get(logFormatId);
      } else {
         Criteria criteria = new Criteria(Column.getColumn("ADSLogParserFormats", "FORMAT_ID"), logFormatId, 0);
         DataObject dataObject = PERSISTENCE.get("ADSLogParserFormats", criteria);
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("ADSLogParserFormats");
            if (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               String logPrefix = (String)row.get("LOG_PREFIX");
               if (logPrefix != null) {
                  formatIdPrefixCache.put(logFormatId, logPrefix);
               }

               return logPrefix;
            }
         }

         return null;
      }
   }

   public static String getFormatLogSuffix(long logFormatId) throws DataAccessException {
      if (formatIdSuffixCache.containsKey(logFormatId) && formatIdSuffixCache.get(logFormatId) != null) {
         return formatIdSuffixCache.get(logFormatId);
      } else {
         Criteria criteria = new Criteria(Column.getColumn("ADSLogParserFormats", "FORMAT_ID"), logFormatId, 0);
         DataObject dataObject = PERSISTENCE.get("ADSLogParserFormats", criteria);
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("ADSLogParserFormats");
            if (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               String logSuffix = (String)row.get("LOG_SUFFIX");
               if (logSuffix != null) {
                  formatIdSuffixCache.put(logFormatId, logSuffix);
               }

               return logSuffix;
            }
         }

         return null;
      }
   }
}
