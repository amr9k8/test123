package com.zoho.mickey.server.readonly.bean;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.mfw.bean.Initializable;
import com.adventnet.persistence.ActionInfo;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.mickey.MEHelper;
import com.zoho.mickey.persistence.bean.WriteOnlyPersistence;
import com.zoho.mickey.server.readonly.DataMarshall;
import com.zoho.mickey.server.readonly.ROUtil;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.openhft.chronicle.queue.ExcerptAppender;
import net.openhft.chronicle.queue.RollCycles;
import net.openhft.chronicle.queue.impl.single.SingleChronicleQueue;
import net.openhft.chronicle.queue.impl.single.SingleChronicleQueueBuilder;
import net.openhft.chronicle.wire.DocumentContext;
import org.json.JSONObject;

public class ChronicleQueueBean implements Initializable, WriteOnlyPersistence {
   private static final Logger LOGGER = Logger.getLogger(ChronicleQueueBean.class.getName());
   private static String server_home = AppResources.SERVER_HOME;
   private static SingleChronicleQueue writeQueue;
   private static Map<String, ChronicleQueueBean.ROCounter> columnVsGenerator = new HashMap<>(1);

   public void initialize(DataObject dobj) {
      if (MEHelper.isServerReadOnly()) {
         writeQueue = SingleChronicleQueueBuilder.binary(Paths.get(server_home, "ro_data")).rollCycle(RollCycles.HOURLY).build();
      }
   }

   @Override
   public DataObject update(DataObject dataObject) throws DataAccessException {
      if (!MEHelper.isServerReadOnly()) {
         throw new UnsupportedOperationException("This operation is not supported in Primary Server");
      } else {
         Object context = ROUtil.getContextHandler().getContext(dataObject);
         this.fillGeneratedValues(dataObject);
         this.writeData(ROUtil.supportedOperations.UPDATE_DO.getOperation(), PersistenceUtil.serializeAsJson(dataObject), context);
         return dataObject;
      }
   }

   @Override
   public int update(UpdateQuery updateQuery) throws DataAccessException {
      if (!MEHelper.isServerReadOnly()) {
         throw new UnsupportedOperationException("This operation is not supported in Primary Server");
      } else {
         Object context = ROUtil.getContextHandler().getContext(updateQuery);
         this.writeData(ROUtil.supportedOperations.UPDATE_QUERY.getOperation(), QueryUtil.updateQueryToJson(updateQuery), context);
         return -1;
      }
   }

   @Override
   public int delete(DeleteQuery deleteQuery) throws DataAccessException {
      if (!MEHelper.isServerReadOnly()) {
         throw new UnsupportedOperationException("This operation is not supported in Primary Server");
      } else {
         Object context = ROUtil.getContextHandler().getContext(deleteQuery);
         this.writeData(ROUtil.supportedOperations.DELETE_QUERY.getOperation(), QueryUtil.deleteQueryToJson(deleteQuery), context);
         return -1;
      }
   }

   @Override
   public DataObject add(DataObject dataObject) throws DataAccessException {
      if (!MEHelper.isServerReadOnly()) {
         throw new UnsupportedOperationException("This operation is not supported in Primary Server");
      } else {
         Object context = ROUtil.getContextHandler().getContext(dataObject);
         this.fillGeneratedValues(dataObject);
         this.writeData(ROUtil.supportedOperations.ADD_DO.getOperation(), PersistenceUtil.serializeAsJson(dataObject), context);
         return dataObject;
      }
   }

   private ChronicleQueueBean.ROCounter getCounter(String tableName, String columnName) throws DataAccessException {
      ChronicleQueueBean.ROCounter generator = columnVsGenerator.get(tableName + "." + columnName);
      if (generator == null) {
         generator = new ChronicleQueueBean.ROCounter(tableName + "||" + columnName);
         DeleteQuery delete = new DeleteQueryImpl("ROTemplateVsData");
         delete.setCriteria(new Criteria(Column.getColumn("ROTemplateVsData", "TEMPLATE"), generator.getName(), 22));
         this.delete(delete);
         columnVsGenerator.put(tableName + "." + columnName, generator);
      }

      return generator;
   }

   private void writeData(String key, JSONObject actualValue, Object context) {
      JSONObject value = new JSONObject();
      value.put("context", context);
      value.put("value", actualValue);
      ExcerptAppender appender = writeQueue.acquireAppender();
      DocumentContext dc = appender.writingDocument();

      try {
         DataMarshall data = new DataMarshall();
         data.setKey(key);
         data.setValue(value.toString());
         dc.wire().getValueOut().typedMarshallable(data);
      } catch (Throwable var11) {
         dc.rollbackOnClose();
         throw var11;
      } finally {
         dc.close();
         appender.close();
      }
   }

   @Override
   public DataObject constructDataObject() throws DataAccessException {
      throw new UnsupportedOperationException();
   }

   @Override
   public void delete(Criteria condition) throws DataAccessException {
      throw new UnsupportedOperationException();
   }

   @Override
   public void delete(Row row) throws DataAccessException {
      throw new UnsupportedOperationException();
   }

   @Override
   public DataObject fillGeneratedValues(DataObject dataObject) throws DataAccessException {
      if (dataObject.containsTable("AaaAccSession") && dataObject.getAddedRows("AaaAccSession").hasNext()) {
         WritableDataObject writableDataObject = (WritableDataObject)dataObject;

         for (ActionInfo insertActInfo : (ArrayList)writableDataObject.getActionsFor("insert").get("AaaAccSession")) {
            Row row = insertActInfo.getValue();
            row.set("SESSION_ID", this.getCounter("AaaAccSession", "SESSION_ID").nextValue());
         }
      }

      return dataObject;
   }

   @Override
   public void add(InsertQueryImpl insertQuery) throws DataAccessException {
      throw new UnsupportedOperationException();
   }

   private class ROCounter {
      private final String name;
      private long count = 0L;

      public ROCounter(String name) {
         try {
            this.name = ROUtil.getROConfig().getIpAddress() + "||" + name;
         } catch (Exception var4) {
            ChronicleQueueBean.LOGGER.log(Level.SEVERE, "Exception occurred while obtaining IPAddress", (Throwable)var4);
            throw new RuntimeException("Exception occurred while obtaining IPAddress", var4);
         }

         this.count = 0L;
      }

      public String nextValue() {
         this.count++;
         return "${" + this.name + "||" + this.count + "}";
      }

      public String getName() {
         return this.name;
      }

      @Override
      public String toString() {
         return "ChronicleQueueBean.ROCounter(name=" + this.getName() + ", count=" + this.count + ")";
      }
   }
}
