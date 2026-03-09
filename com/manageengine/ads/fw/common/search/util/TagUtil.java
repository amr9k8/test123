package com.manageengine.ads.fw.common.search.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.feature.FeatureAdapter;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.search.SearchDataFactory;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TagUtil {
   private static final Logger LOGGER = Logger.getLogger(TagUtil.class.getName());
   public static final Pattern LOCATE_TAG_NAME = Pattern.compile("(#(?:[^\\s]+))");

   public static void hasAccess(Long tagId, String tableName) throws BaseStatusCode {
      try {
         if (!UserHandler.hasFullReadAccess()) {
            Criteria tagCrit = new Criteria(Column.getColumn(tableName, TagUtil.TableNames.valueOf(tableName).pkColumn), tagId, 0);
            tagCrit = tagCrit.and(Column.getColumn(tableName, TagUtil.TableNames.valueOf(tableName).userIdColumn), UserHandler.getUserId(), 0);
            SelectQuery tagQuery = new SelectQueryImpl(Table.getTable(tableName));
            tagQuery.addSelectColumn(Column.getColumn(tableName, "*"));
            tagQuery.setCriteria(tagCrit);
            DataObject tagsDO = DBHandler.getPersistenceObject().get(tagQuery);
            if (tagsDO.isEmpty()) {
               throw BaseStatusCode.getBaseStatusCode(7426);
            }
         }
      } catch (BaseStatusCode var5) {
         throw var5;
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while checking Access ", (Throwable)var6);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public static void validateTagName(String tagName) throws BaseStatusCode {
      if ("".equals(tagName)) {
         throw BaseStatusCode.getBaseStatusCode(7427, "ads.search.tag.errormsg.empty_name");
      } else if (tagName.length() > 30) {
         throw BaseStatusCode.getBaseStatusCode(7427, "ads.search.tag.errormsg.nameislarger");
      } else {
         Matcher m = SearchUtil.LOCATE_SPL_CHAR.matcher(tagName);
         if (m.find()) {
            throw BaseStatusCode.getBaseStatusCode(7427, "ads.search.tag.errormsg.hassplchar");
         }
      }
   }

   public static void validateFeatureLimit(long count) throws Exception {
      FeatureAdapter featureAdapter = ObjectFactory.getInstance().getFeatureAdapter();
      if (featureAdapter.isEnabled("FEATURE_LIMIT_ADAPTER")) {
         featureAdapter.validateFeatureLimit("TAGS", count);
      } else if (count >= SearchDataFactory.MAX_TAG_LIMIT) {
         throw BaseStatusCode.getBaseStatusCode(7431, "ads.search.tag.errormsg.limit_exceeded");
      }
   }

   public static String getUserInfo() throws Exception {
      String userMail = UserHandler.getUserMail(UserHandler.getUserId());
      return userMail == "" ? UserHandler.getUserDisplayName() : userMail;
   }

   public static String getOperator(int condition) {
      String operator = null;
      switch (condition) {
         case 1:
            operator = "=";
            break;
         case 2:
            operator = "!=";
            break;
         case 3:
            operator = "starts_with";
         case 4:
         case 5:
         case 6:
         case 7:
         case 8:
         case 9:
         case 10:
         case 13:
         case 14:
         default:
            break;
         case 11:
            operator = "<";
            break;
         case 12:
            operator = ">";
            break;
         case 15:
            operator = "ends_with";
      }

      return operator;
   }

   public static enum TableNames {
      ADSTagDetails("TAGID", "USER_ID"),
      ADSTagNote("NOTE_ID", "USER_ID");

      public final String pkColumn;
      public final String userIdColumn;

      private TableNames(String pkColumn, String userIdColumn) {
         this.pkColumn = pkColumn;
         this.userIdColumn = userIdColumn;
      }
   }
}
