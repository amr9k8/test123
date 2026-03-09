package com.adventnet.db.persistence.metadata.extended;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ZohoCustomAttributeHandler implements CustomAttributeHandler {
   private static final Logger LOGGER = Logger.getLogger(ZohoCustomAttributeHandler.class.getName());

   @Override
   public boolean setAttribute(String tableName, String columnName, String attributeName, String value) throws IOException, DataAccessException {
      DataObject dobj = DataAccess.get("CustomAttributes", (Criteria)null);
      Properties p = new Properties();
      Row customAttrRow = null;
      String out = null;
      if (dobj.isEmpty()) {
         p.setProperty(this.getKey(tableName, columnName, attributeName), value);
         customAttrRow = new Row("CustomAttributes");
         StringWriter sw = new StringWriter();
         p.store(sw, null);
         out = sw.toString();
         customAttrRow.set("ATTRIBUTES", out.substring(out.indexOf("\n") + 1));
         dobj.addRow(customAttrRow);
      } else {
         customAttrRow = dobj.getFirstRow("CustomAttributes");
         String attributes = (String)customAttrRow.get("ATTRIBUTES");
         p.load(new StringReader(attributes));
         p.setProperty(this.getKey(tableName, columnName, attributeName), value);
         StringWriter sw = new StringWriter();
         p.store(sw, null);
         out = sw.toString();
         customAttrRow.set("ATTRIBUTES", out.substring(out.indexOf("\n") + 1));
         dobj.updateRow(customAttrRow);
      }

      DataAccess.update(dobj);
      return true;
   }

   @Override
   public boolean setAttribute(String tableName, String attributeName, String value) throws IOException, DataAccessException {
      return this.setAttribute(tableName, null, attributeName, value);
   }

   @Override
   public boolean removeAttribute(String tableName, String columnName, String attributeName) throws IOException, DataAccessException {
      DataObject dobj = DataAccess.get("CustomAttributes", (Criteria)null);
      if (dobj.isEmpty()) {
         LOGGER.log(Level.WARNING, "There are no custom attributes to delete");
         return false;
      } else {
         Row customAttrRow = dobj.getFirstRow("CustomAttributes");
         String attributes = (String)customAttrRow.get("ATTRIBUTES");
         Properties p = new Properties();
         p.load(new StringReader(attributes));
         String key = this.getKey(tableName, columnName, attributeName);
         if (p.getProperty(key) == null) {
            LOGGER.log(Level.WARNING, "There is no custom attribute with key :: " + this.getKey(tableName, columnName, attributeName));
            return false;
         } else {
            p.remove(key);
            StringWriter sw = new StringWriter();
            p.store(sw, null);
            String out = sw.toString();
            customAttrRow.set("ATTRIBUTES", out.substring(out.indexOf("\n") + 1));
            dobj.updateRow(customAttrRow);
            DataAccess.update(dobj);
            return true;
         }
      }
   }

   @Override
   public boolean removeAttribute(String tableName, String attributeName) throws IOException, DataAccessException {
      return this.removeAttribute(tableName, null, attributeName);
   }

   public ConcurrentHashMap<String, String> loadDynamicCustomDDAttributes() throws IOException, DataAccessException, MetaDataException {
      if (MetaDataUtil.getTableDefinitionByName("CustomAttributes") == null) {
         return new ConcurrentHashMap<>();
      } else {
         DataObject dobj = DataAccess.get("CustomAttributes", (Criteria)null);
         if (dobj.isEmpty()) {
            return new ConcurrentHashMap<>();
         } else {
            Row customAttrRow = dobj.getFirstRow("CustomAttributes");
            String attributes = (String)customAttrRow.get("ATTRIBUTES");
            Properties p = new Properties();
            p.load(new StringReader(attributes));
            return new ConcurrentHashMap<>(p);
         }
      }
   }

   private String getKey(String tableName, String columnName, String attributeName) {
      String key = null;
      if (columnName != null) {
         key = tableName + "." + columnName + "." + attributeName;
      } else {
         key = tableName + "." + attributeName;
      }

      return key;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Map loadDynamicCustomDDAttributes() throws IOException, DataAccessException, MetaDataException {
      return this.loadDynamicCustomDDAttributes();
   }
}
