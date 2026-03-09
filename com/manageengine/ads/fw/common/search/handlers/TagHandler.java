package com.manageengine.ads.fw.common.search.handlers;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.logtypefields.LogtypeFieldUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.search.SearchDataFactory;
import com.manageengine.ads.fw.common.search.util.TagUtil;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class TagHandler {
   private static final Logger LOGGER = Logger.getLogger(TagHandler.class.getName());
   private JSONObject tagCriteria = new JSONObject();
   private List<String> logTypeKeys = new ArrayList<>();
   private LinkedHashMap<Long, TagHandler.TagCriteria> criteriaList = null;

   public String checkAndReplace(String query) throws BaseStatusCode, JSONException, Exception {
      LOGGER.log(Level.INFO, "Initial query: {0}", new Object[]{query});
      JSONArray tagNames = new JSONArray();
      String[] queries = query.split(" AND| OR");

      for (String s : queries) {
         Matcher m = TagUtil.LOCATE_TAG_NAME.matcher(s.trim());
         if (m.matches()) {
            tagNames.put(m.group(1).substring(1).trim());
         }
      }

      this.populateCriteriaForTags(tagNames);
      Matcher m = TagUtil.LOCATE_TAG_NAME.matcher(query);
      StringBuffer sb = new StringBuffer();

      while (m.find()) {
         String tagName = m.group(1);
         String criteria = this.getCriteria(tagName.substring(1).trim());
         criteria = criteria.replaceAll("\\\\", "\\\\\\\\");
         m.appendReplacement(sb, Matcher.quoteReplacement(criteria));
      }

      m.appendTail(sb);
      query = sb.toString();
      LOGGER.log(Level.INFO, "Replaced query: {0}", new Object[]{query});
      return query;
   }

   private void populateCriteriaForTags(JSONArray tagNames) throws BaseStatusCode {
      try {
         SelectQuery tagQuery = new SelectQueryImpl(Table.getTable("ADSTagDetails"));
         tagQuery.addSelectColumn(Column.getColumn("ADSTagDetails", "*"));
         if (tagNames.length() > 0) {
            Criteria tagNameCrit = new Criteria(Column.getColumn("ADSTagDetails", "TAG_NAME"), JSONUtil.getStringArray(tagNames), 8);
            if (!UserHandler.isAdmin()) {
               tagNameCrit = tagNameCrit.and(new Criteria(Column.getColumn("ADSTagDetails", "USER_ID"), UserHandler.getUserId(), 0));
            }

            tagQuery.setCriteria(tagNameCrit);
         }

         DataObject tagsDO = DBHandler.getPersistenceObject().get(tagQuery);
         if (!tagsDO.isEmpty()) {
            Iterator<?> tagIterator = tagsDO.getRows("ADSTagDetails");

            while (tagIterator.hasNext()) {
               Row tagRow = (Row)tagIterator.next();
               this.tagCriteria.put((String)tagRow.get("TAG_NAME"), tagRow.get("TAG_CRITERIA"));
            }
         }
      } catch (DataAccessException var6) {
         LOGGER.log(Level.SEVERE, "Exception while populating tagCriteria ", (Throwable)var6);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while populating tagCriteria ", (Throwable)var7);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   private String getCriteria(String tagName) throws Exception {
      if (this.tagCriteria.has(tagName)) {
         JSONObject criteria = new JSONObject(this.tagCriteria.optString(tagName, new JSONObject().toString()));
         return "( " + getCriteriaString(criteria) + " )";
      } else {
         return "888" + tagName;
      }
   }

   public LinkedHashMap<Long, TagHandler.TagCriteria> loadTagDetailsFrmDB() throws BaseStatusCode {
      if (this.criteriaList == null) {
         LinkedHashMap<Long, TagHandler.TagCriteria> criteriaLists = new LinkedHashMap<>();

         try {
            Table table = Table.getTable("ADSTagDetails");
            SelectQueryImpl sql = new SelectQueryImpl(table);
            sql.addSelectColumn(Column.getColumn("ADSTagDetails", "*"));
            if (!UserHandler.isAdmin()) {
               sql.setCriteria(new Criteria(Column.getColumn("ADSTagDetails", "USER_ID"), UserHandler.getUserId(), 0));
            }

            DataObject tagDetailsDO = DBHandler.getPersistenceObject().get(sql);
            if (!tagDetailsDO.isEmpty()) {
               Iterator<?> rows = tagDetailsDO.getRows("ADSTagDetails");

               while (rows.hasNext()) {
                  Row tagRow = (Row)rows.next();
                  String criteriaString = (String)tagRow.get("TAG_CRITERIA");
                  String tagName = (String)tagRow.get("TAG_NAME");
                  Long tagID = (Long)tagRow.get("TAGID");
                  criteriaLists.put(tagID, new TagHandler.TagCriteria(this.getCriteriaArray(new JSONObject(criteriaString)), tagName, tagID));
               }
            }

            this.criteriaList = criteriaLists;
         } catch (DataAccessException var10) {
            LOGGER.log(Level.SEVERE, "Exception while loading tags ", (Throwable)var10);
            throw BaseStatusCode.getBaseStatusCode(7429);
         } catch (Exception var11) {
            LOGGER.log(Level.SEVERE, "Exception while loading tags ", (Throwable)var11);
            throw BaseStatusCode.getBaseStatusCode(65535);
         }
      }

      return this.criteriaList;
   }

   public JSONArray addTags(JSONObject fieldVsValue) throws BaseStatusCode, JSONException {
      JSONArray tagsList = new JSONArray();
      LinkedHashMap<Long, TagHandler.TagCriteria> criteriaList = this.loadTagDetailsFrmDB();
      Collection<TagHandler.TagCriteria> criteriaAsCollection = criteriaList.values();
      List<String> logtypeKeys = this.getLogTypeKeys();

      for (TagHandler.TagCriteria crtObj : criteriaAsCollection) {
         boolean isMatched = true;
         boolean isFieldFormat = false;
         LOGGER.log(Level.FINE, "Adding tag : {0}", crtObj.getTagName());
         Iterator<Entry<String, List<TagHandler.ValueAndComparator>>> itr = crtObj.getCriteria();

         while (itr.hasNext() && isMatched) {
            Entry<String, List<TagHandler.ValueAndComparator>> e = itr.next();

            for (TagHandler.ValueAndComparator holder : e.getValue()) {
               String logTypeKey = e.getKey();
               String valueFromMap = null;
               if (logTypeKey.equals("logtype")) {
                  for (String logtypeKey : logtypeKeys) {
                     if (fieldVsValue.has(logtypeKey)) {
                        valueFromMap = String.valueOf(fieldVsValue.get(logtypeKey));
                        break;
                     }
                  }
               } else if (!SearchDataFactory.FIELDFORMAT_TIME_FIELDS.contains(logTypeKey) && !SearchDataFactory.FIELDFORMAT_SIZE_FIELDS.contains(logTypeKey)) {
                  valueFromMap = fieldVsValue.has(logTypeKey) ? String.valueOf(fieldVsValue.get(logTypeKey)) : null;
               } else {
                  isFieldFormat = true;
                  valueFromMap = fieldVsValue.optString("_zlf_" + logTypeKey, null);
               }

               if (valueFromMap == null) {
                  valueFromMap = "-";
               }

               valueFromMap = valueFromMap.replace(
                  Objects.requireNonNull(SearchDataFactory.getSearchConfigProperty("ads.search.result.highlight.starttag", "")), ""
               );
               valueFromMap = valueFromMap.replace(
                  Objects.requireNonNull(SearchDataFactory.getSearchConfigProperty("ads.search.result.highlight.endtag", "")), ""
               );
               boolean match = this.compare(valueFromMap, holder.getValue(), holder.getComparator());
               if (isFieldFormat && !match && fieldVsValue.has(logTypeKey)) {
                  String var22 = String.valueOf(fieldVsValue.get(logTypeKey));
                  String var23 = var22.replace(
                     Objects.requireNonNull(SearchDataFactory.getSearchConfigProperty("ads.search.result.highlight.starttag", "")), ""
                  );
                  valueFromMap = var23.replace(Objects.requireNonNull(SearchDataFactory.getSearchConfigProperty("ads.search.result.highlight.endtag", "")), "");
                  match = this.compare(valueFromMap, holder.getValue(), holder.getComparator());
               }

               LOGGER.log(
                  Level.FINE,
                  "value from map : {0}, value {1}, comparator {2}, match : {3} for key : {3}",
                  new Object[]{valueFromMap, holder.getValue().toString(), holder.getComparator(), match, logTypeKey}
               );
               if (!match) {
                  isMatched = false;
                  break;
               }
            }
         }

         if (isMatched) {
            JSONObject tag = new JSONObject();
            tag.put("NAME", crtObj.getTagName());
            tag.put("ID", crtObj.tagId);
            tagsList.put(tag);
         }
      }

      return tagsList;
   }

   private boolean compare(String valueFromMap, String[] givenValues, int comparator) {
      if (valueFromMap == null) {
         return false;
      } else {
         boolean toReturn = false;
         String valueFromMapInLowerCase = valueFromMap.toLowerCase();
         switch (comparator) {
            case 1:
               for (String toCompareWithxxx : givenValues) {
                  if (valueFromMap.equals(toCompareWithxxx)) {
                     return true;
                  }
               }
               break;
            case 2:
               for (String toCompareWithxx : givenValues) {
                  if (!valueFromMap.equals(toCompareWithxx)) {
                     return true;
                  }
               }
               break;
            case 3:
               for (String toCompareWithx : givenValues) {
                  if (valueFromMapInLowerCase.startsWith(toCompareWithx.toLowerCase())) {
                     return true;
                  }
               }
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
               String givenValue = givenValues[0];

               try {
                  toReturn = Integer.parseInt(valueFromMap) < Integer.parseInt(givenValue);
               } catch (Exception var11) {
                  toReturn = valueFromMap.compareTo(givenValue) < 0;
               }

               return toReturn;
            case 12:
               String givenValue = givenValues[0];

               try {
                  return Integer.parseInt(valueFromMap) > Integer.parseInt(givenValue);
               } catch (Exception var10) {
                  return valueFromMap.compareTo(givenValue) > 0;
               }
            case 15:
               for (String toCompareWith : givenValues) {
                  if (valueFromMapInLowerCase.endsWith(toCompareWith.toLowerCase())) {
                     return true;
                  }
               }
         }

         return toReturn;
      }
   }

   public Iterator<?> getAllTagNames() throws BaseStatusCode {
      try {
         SelectQuery tableDetailsQuery = new SelectQueryImpl(Table.getTable("ADSTagDetails"));
         tableDetailsQuery.addSelectColumn(Column.getColumn("ADSTagDetails", "TAG_NAME"));
         tableDetailsQuery.addSelectColumn(Column.getColumn("ADSTagDetails", "TAGID"));
         if (!UserHandler.isAdmin()) {
            tableDetailsQuery.setCriteria(new Criteria(Column.getColumn("ADSTagDetails", "USER_ID"), UserHandler.getUserId(), 0));
         }

         return DBHandler.getPersistenceObject().get(tableDetailsQuery).getRows("ADSTagDetails");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while getting all tagNames ", (Throwable)var2);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public JSONArray getTagNamesArray() throws BaseStatusCode {
      LOGGER.log(Level.INFO, "Getting tags name list");
      Iterator<?> tagNames = this.getAllTagNames();
      JSONArray tagNameArray = new JSONArray();

      while (tagNames.hasNext()) {
         Row tagName = (Row)tagNames.next();
         tagNameArray.put(tagName.get("TAG_NAME"));
      }

      return tagNameArray;
   }

   public void delete(Long id, String tableName) throws BaseStatusCode {
      TagUtil.hasAccess(id, tableName);

      try {
         Criteria deleteCrt = new Criteria(Column.getColumn(tableName, TagUtil.TableNames.valueOf(tableName).pkColumn), id, 0);
         DBHandler.getPersistenceObject().delete(deleteCrt);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while deleting ", (Throwable)var4);
         throw BaseStatusCode.getBaseStatusCode(7433);
      }
   }

   public JSONObject getCriteria(Long tagId) throws BaseStatusCode {
      TagUtil.hasAccess(tagId, "ADSTagDetails");

      try {
         SelectQuery tagCritQuery = new SelectQueryImpl(Table.getTable("ADSTagDetails"));
         tagCritQuery.addSelectColumn(Column.getColumn("ADSTagDetails", "*"));
         tagCritQuery.setCriteria(new Criteria(Column.getColumn("ADSTagDetails", "TAGID"), tagId, 0));
         DataObject tagCritDO = DBHandler.getPersistenceObject().get(tagCritQuery);
         if (tagCritDO.isEmpty()) {
            throw BaseStatusCode.getBaseStatusCode(7429);
         } else {
            Row tagRow = tagCritDO.getRow("ADSTagDetails");
            return this.getCriteriaWithTitle(new JSONObject((String)tagRow.get("TAG_CRITERIA")));
         }
      } catch (BaseStatusCode var5) {
         throw var5;
      } catch (DataAccessException var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting tag criteria  ", (Throwable)var6);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting tag criteria  ", (Throwable)var7);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public JSONArray getNoteDetails(Long tagId) throws BaseStatusCode {
      try {
         if (!UserHandler.hasFullReadAccess()) {
            TagUtil.hasAccess(tagId, "ADSTagDetails");
         }

         JSONArray notes = new JSONArray();
         SelectQuery notesQuery = new SelectQueryImpl(Table.getTable("ADSTagNote"));
         notesQuery.addSelectColumn(Column.getColumn("ADSTagNote", "*"));
         notesQuery.setCriteria(new Criteria(Column.getColumn("ADSTagNote", "TAGID"), tagId, 0));
         DataObject notesDO = DBHandler.getPersistenceObject().get(notesQuery);
         if (notesDO.isEmpty()) {
            throw BaseStatusCode.getBaseStatusCode(7430);
         } else {
            Iterator tagNotesRows = notesDO.getRows("ADSTagNote");

            while (tagNotesRows.hasNext()) {
               Row tagNotesRow = (Row)tagNotesRows.next();
               JSONObject note = new JSONObject();
               note.put("NOTE", tagNotesRow.get("TAG_NOTE"));
               note.put("USER", tagNotesRow.get("ADDED_BY"));
               note.put("NOTE_ID", tagNotesRow.get("NOTE_ID"));
               notes.put(note);
            }

            return notes;
         }
      } catch (BaseStatusCode var8) {
         throw var8;
      } catch (DataAccessException var9) {
         LOGGER.log(Level.SEVERE, "Exception while getting note ", (Throwable)var9);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception while getting note ", (Throwable)var10);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public void update(Long id, String value) throws BaseStatusCode {
      TagUtil.hasAccess(id, "ADSTagDetails");

      try {
         Criteria updateCriteria = new Criteria(Column.getColumn("ADSTagDetails", TagHandler.TableNames.valueOf("ADSTagDetails").pkColumn), id, 0);
         UpdateQuery updateQuery = new UpdateQueryImpl("ADSTagDetails");
         updateQuery.setCriteria(updateCriteria);
         updateQuery.setUpdateColumn("TAG_CRITERIA", value);
         DBHandler.getPersistenceObject().update(updateQuery);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while updating ", (Throwable)var5);
         throw BaseStatusCode.getBaseStatusCode(7432);
      }
   }

   public void editTag(Long tagID, String note, String criteria, boolean isEditable) throws BaseStatusCode {
      try {
         String userInfo = TagUtil.getUserInfo();
         DataObject tagNoteDO = new WritableDataObject();
         if (note != null && !note.isEmpty()) {
            TagUtil.hasAccess(tagID, "ADSTagDetails");
            Row tagNoteRow = new Row("ADSTagNote");
            tagNoteRow.set("TAGID", tagID);
            tagNoteRow.set("TAG_NOTE", note);
            tagNoteRow.set("ADDED_BY", userInfo);
            tagNoteRow.set("USER_ID", UserHandler.getUserId());
            tagNoteDO.addRow(tagNoteRow);
            DBHandler.getPersistenceObject().add(tagNoteDO);
         }

         if (isEditable) {
            this.update(tagID, criteria);
         }
      } catch (DataAccessException var8) {
         LOGGER.log(Level.SEVERE, "Exception while editing ", (Throwable)var8);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (BaseStatusCode var9) {
         throw var9;
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception while editing ", (Throwable)var10);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public void addTag(String name, String note, String criteria) throws BaseStatusCode {
      try {
         TagUtil.validateTagName(name);
         String userInfo = TagUtil.getUserInfo();
         SelectQuery tagsCountQuery = new SelectQueryImpl(Table.getTable("ADSTagDetails"));
         Criteria tagNameCrit = new Criteria(Column.getColumn("ADSTagDetails", "USER_ID"), UserHandler.getUserId(), 0);
         tagsCountQuery.setCriteria(tagNameCrit);
         long count = DBUtilHandler.getTotalCount(tagsCountQuery);
         TagUtil.validateFeatureLimit(count);
         tagNameCrit = tagNameCrit.and(new Criteria(Column.getColumn("ADSTagDetails", "TAG_NAME"), name, 0));
         DataObject tagNameDO = DBHandler.getPersistenceObject().get("ADSTagDetails", tagNameCrit);
         if (tagNameDO.isEmpty()) {
            DataObject tagDO = new WritableDataObject();
            Row tagDetailRow = new Row("ADSTagDetails");
            tagDetailRow.set("TAG_NAME", name);
            tagDetailRow.set("USER_ID", UserHandler.getUserId());
            tagDetailRow.set("TAG_CRITERIA", criteria);
            tagDO.addRow(tagDetailRow);
            if (note != null && userInfo != null && !note.isEmpty()) {
               Row tagNoteRow = new Row("ADSTagNote");
               tagNoteRow.set("TAGID", tagDetailRow.get("TAGID"));
               tagNoteRow.set("ADDED_BY", userInfo);
               tagNoteRow.set("TAG_NOTE", note);
               tagNoteRow.set("USER_ID", UserHandler.getUserId());
               tagDO.addRow(tagNoteRow);
            }

            DBHandler.getPersistenceObject().add(tagDO);
         } else {
            throw BaseStatusCode.getBaseStatusCode(2000, "ads.search.tag.errormsg.duplicate");
         }
      } catch (DataAccessException var13) {
         LOGGER.log(Level.SEVERE, "Exception while adding tag ", (Throwable)var13);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (BaseStatusCode var14) {
         throw var14;
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception while adding tag ", (Throwable)var15);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   private String getUserInfo() throws Exception {
      String userMail = UserHandler.getUserMail(UserHandler.getUserId());
      return userMail == "" ? UserHandler.getUserDisplayName() : userMail;
   }

   public JSONObject getTag(Long tagID) throws BaseStatusCode {
      return this.getTag(tagID, false);
   }

   public JSONObject getTag(Long tagID, boolean isDataForClient) throws BaseStatusCode {
      TagUtil.hasAccess(tagID, "ADSTagDetails");
      JSONObject tag = new JSONObject();

      try {
         Criteria tagCrit = new Criteria(Column.getColumn("ADSTagDetails", "TAGID"), tagID, 0);
         SelectQuery tagQuery = new SelectQueryImpl(Table.getTable("ADSTagDetails"));
         tagQuery.setCriteria(tagCrit);
         tagQuery.addJoin(new Join("ADSTagDetails", "ADSTagNote", new String[]{"TAGID"}, new String[]{"TAGID"}, 1));
         tagQuery.addSelectColumn(Column.getColumn("ADSTagDetails", "*"));
         tagQuery.addSelectColumn(Column.getColumn("ADSTagNote", "*"));
         DataObject tagDO = DBHandler.getPersistenceObject().get(tagQuery);
         if (tagDO.isEmpty()) {
            throw BaseStatusCode.getBaseStatusCode(7430, "ads.search.tag.errormsg.notfound");
         } else {
            Row row = tagDO.getRow("ADSTagDetails");
            boolean isEditable = UserHandler.isAdmin() || String.valueOf((Long)row.get("USER_ID")).equals(String.valueOf(UserHandler.getUserId()));
            tag.put("TAG_NAME", row.get("TAG_NAME"));
            if (!isDataForClient) {
               tag.put("IS_EDITABLE", Boolean.toString(isEditable));
            }

            JSONObject criteria = this.getCriteriaWithTitle(new JSONObject((String)row.get("TAG_CRITERIA")));
            tag.put("CRITERIA", isDataForClient ? getCriteriaString(criteria) : criteria);
            JSONArray notes = new JSONArray();
            if (tagDO.size("ADSTagNote") > 0) {
               Iterator<?> rows = tagDO.getRows("ADSTagNote");

               while (rows.hasNext()) {
                  Row tagRow = (Row)rows.next();
                  JSONObject note = new JSONObject();
                  if (!isDataForClient) {
                     note.put("NOTE", tagRow.get("TAG_NOTE"));
                  }

                  note.put("USER", tagRow.get("ADDED_BY"));
                  note.put("NOTE_ID", tagRow.get("NOTE_ID"));
                  notes.put(note);
               }
            }

            if (notes.length() > 0) {
               tag.put("NOTES", notes);
            }

            return tag;
         }
      } catch (BaseStatusCode var14) {
         throw var14;
      } catch (DataAccessException var15) {
         LOGGER.log(Level.SEVERE, "Exception while getting tag ", (Throwable)var15);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception while getting tag ", (Throwable)var16);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public JSONObject getCriteriaWithTitle(JSONObject tagCriteria) throws Exception {
      ADSResourceBundle adsResourceBundle = I18N.getInstance().getBundle();
      Map<String, String> customADSFieldsNameMap = LogtypeFieldUtil.getCustomFieldNameToDisplayNameMap();

      for (JSONObject crit : ((JSONObject)tagCriteria.getJSONArray("crit").get(0)).getJSONArray("crit")) {
         crit.put("title", customADSFieldsNameMap.getOrDefault(crit.getString("key"), adsResourceBundle.getString(crit.getString("key"))));
      }

      return tagCriteria;
   }

   public JSONArray getCriteriaArray(JSONObject criteria) throws JSONException {
      return criteria.getJSONArray("crit").getJSONObject(0).getJSONArray("crit");
   }

   public static String getCriteriaString(JSONObject criteria) throws Exception {
      return getCriteriaString(criteria, false);
   }

   public static String getCriteriaString(JSONObject criteria, boolean isTranslated) throws Exception {
      ADSResourceBundle adsResourceBundle = I18N.getInstance().getBundle();
      StringBuilder criteriaString = new StringBuilder();
      Map<String, String> customADSFieldsNameMap = LogtypeFieldUtil.getCustomFieldNameToDisplayNameMap();
      JSONArray critArray = criteria.getJSONArray("crit").getJSONObject(0).getJSONArray("crit");

      for (int index = 0; index < critArray.length(); index++) {
         if (criteriaString.length() > 0) {
            criteriaString.append(" ").append(isTranslated ? adsResourceBundle.getString("ads.AND") : "AND").append(" ");
         }

         JSONObject critObject = critArray.getJSONObject(index);
         String field = critObject.optString("key", null);
         if (isTranslated) {
            String customField = customADSFieldsNameMap.get(field);
            if (customField != null) {
               field = customField;
            } else {
               field = adsResourceBundle.getString(field);
            }
         }

         int operator = critObject.getInt("condi");
         String[] values = critObject.optString("value").split(",");
         StringBuilder crit = new StringBuilder();

         for (String value : values) {
            if (crit.length() > 0) {
               crit.append(" ").append(isTranslated ? adsResourceBundle.getString("ads.OR") : "OR").append(" ");
            }

            if (operator == 3) {
               crit.append(field).append(" ");
               crit.append(TagUtil.getOperator(1)).append(" \"");
               crit.append(value).append("*\"");
            } else if (operator == 15) {
               crit.append(field).append(" ");
               crit.append(TagUtil.getOperator(1)).append(" \"");
               crit.append("*").append(value).append("\"");
            } else {
               crit.append(field).append(" ");
               crit.append(TagUtil.getOperator(operator)).append(" \"");
               crit.append(value).append("\"");
            }
         }

         if (values.length > 1) {
            crit.insert(0, "(").append(")");
         }

         criteriaString.append(crit.toString());
      }

      return criteriaString.toString();
   }

   public static String getOperator(int condition) {
      return getOperator(condition, false);
   }

   public static String getOperator(int condition, boolean isTranslated) {
      String operator = null;
      switch (condition) {
         case 1:
            operator = "=";
            break;
         case 2:
            operator = "!=";
            break;
         case 3:
            operator = isTranslated ? "ads.common.condition.starts_with" : "starts_with";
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
            operator = isTranslated ? "ads.common.condition.ends_with" : "ends_with";
      }

      return operator;
   }

   private List<String> getLogTypeKeys() {
      if (this.logTypeKeys.isEmpty()) {
         String[] logTypeKey = SearchDataFactory.getSearchConfigProperty("ads.search.logtype.keys", "").split(",");
         this.logTypeKeys.addAll(Arrays.asList(logTypeKey));
      }

      return this.logTypeKeys;
   }

   public static String getTagName(Long tagId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSTagDetails", "TAGID"), tagId, 0);
         DataObject dataObject = DBHandler.getPersistenceObject().get("ADSTagDetails", criteria);
         return dataObject.isEmpty() ? null : (String)dataObject.getRow("ADSTagDetails").get("TAG_NAME");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getTagName", (Throwable)var3);
         return null;
      }
   }

   private static enum TableNames {
      ADSTagDetails("TAGID", "USER_ID"),
      ADSTagNote("NOTE_ID", "USER_ID");

      private final String pkColumn;
      private final String userIdColumn;

      private TableNames(String pkColumn, String userIdColumn) {
         this.pkColumn = pkColumn;
         this.userIdColumn = userIdColumn;
      }
   }

   public class TagCriteria {
      private HashMap<String, List<TagHandler.ValueAndComparator>> store = new HashMap<>();
      private String tagName;
      private long tagId;

      TagCriteria(JSONArray crtArray, String tagName, long tagId) throws JSONException {
         this.tagName = tagName;
         this.tagId = tagId;

         for (int index = 0; index < crtArray.length(); index++) {
            JSONObject tagCrit = crtArray.getJSONObject(index);
            String fieldName = (String)tagCrit.get("key");
            String fieldValue = (String)tagCrit.get("value");
            int comparator = (Integer)tagCrit.get("condi");
            if (!this.store.containsKey(fieldName.trim())) {
               List<TagHandler.ValueAndComparator> holders = new ArrayList<>();
               holders.add(new TagHandler.ValueAndComparator(fieldValue.trim(), comparator));
               this.store.put(fieldName.trim(), holders);
            } else {
               List<TagHandler.ValueAndComparator> holders = this.store.get(fieldName.trim());
               holders.add(new TagHandler.ValueAndComparator(fieldValue.trim(), comparator));
            }
         }
      }

      public Iterator<Entry<String, List<TagHandler.ValueAndComparator>>> getCriteria() {
         return this.store.entrySet().iterator();
      }

      private String getTagName() {
         return this.tagName;
      }

      public long getID() {
         return this.tagId;
      }
   }

   public static class ValueAndComparator {
      String value;
      int comparator;
      String strComparator;

      ValueAndComparator(String value, int comparator) {
         this.value = value;
         this.comparator = comparator;
         switch (comparator) {
            case 1:
               this.strComparator = "=";
               break;
            case 2:
               this.strComparator = "!=";
               break;
            case 3:
               this.strComparator = "starts with";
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
               this.strComparator = "<";
               break;
            case 12:
               this.strComparator = ">";
               break;
            case 15:
               this.strComparator = "ends with";
         }
      }

      String[] getValue() {
         return this.value.split(",");
      }

      int getComparator() {
         return this.comparator;
      }
   }
}
