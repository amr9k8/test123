package com.adventnet.ds.query;

import com.adventnet.db.adapter.BulkInsertObject;
import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.DTTransformationUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.SequenceGenerator;
import com.adventnet.db.persistence.metadata.AllowedValues;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.internal.SequenceGeneratorRepository;
import com.zoho.mickey.api.DataTypeUtil;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

public class BulkLoad implements AutoCloseable {
   private static final Logger LOGGER = Logger.getLogger(BulkLoad.class.getName());
   private Connection connection;
   private DBAdapter dbAdapter;
   private String tableName = "";
   private int sizeOfBufferInMB = 1;
   private int idleTimeOutInSecs = 300;
   private Object[] rowLvlByteValues;
   private BulkInsertObject bulkInsertObject;
   private Timer t1;
   private RelationalAPI relApi = RelationalAPI.getInstance();
   private boolean initStream = Boolean.FALSE;
   private boolean isConnectionCreated = Boolean.FALSE;
   private AtomicBoolean isFlushed = new AtomicBoolean(true);
   private boolean empty = Boolean.TRUE;
   private boolean check = Boolean.FALSE;
   private boolean isFirstRow = Boolean.TRUE;
   private boolean bulkHalt = Boolean.TRUE;
   private boolean fillUvg = Boolean.FALSE;
   private long lastWrite = 0L;
   private boolean fillDefaultValue = Boolean.FALSE;
   private TableDefinition tableDef = null;
   private List<String> colNames = null;
   private Throwable error = null;
   private boolean keyOpen = Boolean.FALSE;
   public boolean timerHaltInvoked = Boolean.FALSE;
   public static final byte DELIMITER = 9;
   public static final byte LINETERMINATOR = 13;
   public long counter = 0L;
   public int psBatchSize = 500;
   public boolean createTempTable = false;
   public boolean containsEncryptedColumns = false;
   private String dbName = null;
   private int[] recomputedIndex;
   private boolean isJsondc = false;
   private boolean isArchivedTable = false;
   private String archivedTableName = null;
   HashMap<String, SequenceGenerator> map = null;
   int index = -1;

   public BulkLoad(String tableName) throws SQLException, MetaDataException {
      this(tableName, null, null);
   }

   public BulkLoad(String tableName, Connection connection, DBAdapter dba) throws SQLException, MetaDataException {
      this(tableName, null, connection, dba);
   }

   public BulkLoad(String liveTableName, String archivedTableName, Connection connection, DBAdapter dba) throws SQLException, MetaDataException {
      LOGGER.log(Level.FINE, "*********************************************************************************************************************");
      LOGGER.log(Level.FINE, "BulkLoad Program Commencing...(using 3 argument constructor)");
      this.initConnection(connection);
      this.setDBAdapter(dba);
      this.tableName = liveTableName;
      this.dbName = PersistenceInitializer.getConfigurationValue("DBName");
      this.lastWrite = Calendar.getInstance().getTimeInMillis();
      if (archivedTableName != null) {
         this.isArchivedTable = true;
         this.archivedTableName = archivedTableName;
      }

      this.initDef();
   }

   public String getArchivedTableName() {
      return this.archivedTableName;
   }

   public void setDBName(String name) {
      this.dbName = name;
   }

   public String getDBName() {
      return this.dbName;
   }

   public boolean isArchivedTable() {
      return this.isArchivedTable;
   }

   public void setColumnNames(List<String> columnNames) {
      this.colNames = columnNames;
   }

   public List<String> getColumnNames() {
      return this.colNames;
   }

   private void initDef() throws MetaDataException {
      try {
         this.tableDef = MetaDataUtil.getTableDefinitionByName(this.tableName);
         if (this.tableDef != null) {
            this.colNames = this.tableDef.getColumnNames();
            this.createTempTable(false);
            if (this.tableDef.getPhysicalColumns() != null && !this.tableDef.getPhysicalColumns().isEmpty()) {
               this.isJsondc = true;
            }
         }
      } catch (MetaDataException var2) {
         var2.printStackTrace();
      }
   }

   public String geDBName() {
      return this.dbName;
   }

   private void setDBAdapter(DBAdapter dba) {
      if (null != dba) {
         this.dbAdapter = dba;
      } else {
         this.dbAdapter = this.relApi.getDBAdapter();
      }
   }

   private void initConnection(Connection connection) throws SQLException {
      if (null == connection) {
         this.connection = RelationalAPI.getInstance().getConnection();
         this.isConnectionCreated = true;
      } else {
         this.connection = connection;
      }
   }

   public void setBufferSize(int size) {
      if (this.bulkInsertObject != null) {
         LOGGER.log(Level.WARNING, "BufferSize should be set before setting the bulk-insert values");
      } else {
         this.sizeOfBufferInMB = size;
      }
   }

   public void setIdleTimeOut(int timeout) {
      if (this.bulkInsertObject != null) {
         LOGGER.log(Level.WARNING, "setIdleTimeOut should be set before setting the bulk-insert values");
      } else {
         this.idleTimeOutInSecs = timeout;
      }
   }

   public void enableDataTypeCheck(Boolean check) {
      if (this.bulkInsertObject != null) {
         LOGGER.log(Level.WARNING, "enableDataTypeCheck should be set before setting the bulk-insert values");
      } else {
         this.check = check;
      }
   }

   public void createTempTable(Boolean createTempTable) {
      if (this.bulkInsertObject != null) {
         LOGGER.log(Level.WARNING, "createTempTable should be set before setting the bulk-insert values");
      } else {
         if (null != this.tableDef) {
            if (this.tableDef.getEncryptedColumnNames().size() > 0) {
               LOGGER.info("Setting createTempTable to true since table has encrypted columns, to avoid data inconsistency/corruption!");
               this.createTempTable = true;
            }
         } else {
            this.createTempTable = createTempTable;
         }
      }
   }

   public void setBatchSize(int batchSize) {
      if (this.bulkInsertObject != null) {
         LOGGER.log(Level.WARNING, "setBatchSize should be set before setting the bulk-insert values");
      } else {
         this.psBatchSize = batchSize;
      }
   }

   public void setAutoFillUVG(boolean fill) throws Exception {
      if (this.bulkInsertObject != null) {
         LOGGER.log(Level.WARNING, "setBatchSize should be set before setting the bulk-insert values");
      } else {
         this.fillUvg = fill;
         if (this.fillUvg && this.tableDef != null) {
            this.fetchUVGDetails();
         }
      }
   }

   public void setFillDefaultValues(boolean fillDefaultValue) {
      if (this.bulkInsertObject != null) {
         LOGGER.log(Level.WARNING, "setFillDefaultValues should be set before setting the bulk-insert values");
      } else {
         this.fillDefaultValue = fillDefaultValue;
      }
   }

   private void fetchUVGDetails() throws Exception {
      ColumnDefinition cd = null;
      this.map = new HashMap<>();

      for (String colName : this.colNames) {
         cd = this.tableDef.getColumnDefinitionByName(colName);
         if (cd != null && null != cd.getUniqueValueGeneration()) {
            this.map.put(cd.getColumnName(), this.getSequence(cd.getUniqueValueGeneration()));
         }
      }
   }

   private synchronized SequenceGenerator getSequence(UniqueValueGeneration uvgName) throws Exception {
      SequenceGenerator gen = SequenceGeneratorRepository.get(uvgName.getGeneratorName());
      if (gen == null) {
         try {
            SequenceGeneratorRepository.initGeneratorValues(this.tableDef);
            gen = SequenceGeneratorRepository.get(uvgName.getGeneratorName());
         } catch (Exception var4) {
            throw new DataAccessException("Problem in initializing the SequenceGenerator for the tableName : " + this.tableName, var4);
         }
      }

      return gen;
   }

   private void checkStream() throws Exception {
      try {
         if (!this.initStream) {
            this.bulkInsertObject = this.dbAdapter.createBulkInsertObject(this);
            this.initStream = true;
            this.isFlushed.set(false);
            this.rowLvlByteValues = new Object[this.bulkInsertObject.getColNames().size()];
            this.resetValues();
            Callable<?> bulkExecTask = new BulkLoad.BulkExecutor(this);
            this.dbAdapter.getBulkThreadExecutor().submit(bulkExecTask);
            LOGGER.log(Level.INFO, "*** Bulk Load Operations Thread Started :: [{0}] ***", this.getTableName());
            this.t1 = new Timer();
            this.t1.schedule(new BulkLoad.HaltTask(this), 0L, this.idleTimeOutInSecs * 1000);
         }
      } catch (Exception var2) {
         LOGGER.log(Level.INFO, "Problem While Creating Stream!!!");
         var2.printStackTrace();
         throw var2;
      }
   }

   private void resetValues() throws Exception {
      ColumnDefinition cDef = null;

      for (String colName : this.colNames) {
         if (this.tableDef != null) {
            cDef = this.tableDef.getColumnDefinitionByName(colName);
            if (this.fillDefaultValue && null != cDef.getDefaultValue()) {
               this.rowLvlByteValues[this.getActualColumnPosition(this.colNames.indexOf(colName) + 1) - 1] = cDef.getDefaultValue();
            } else {
               this.rowLvlByteValues[this.getActualColumnPosition(this.colNames.indexOf(colName) + 1) - 1] = null;
            }
         } else {
            this.rowLvlByteValues[this.getActualColumnPosition(this.colNames.indexOf(colName) + 1) - 1] = null;
         }
      }
   }

   private void writeData(int columnPosition, Object value) throws Exception {
      int actualPosition = 0;

      try {
         actualPosition = this.getActualColumnPosition(columnPosition);
      } catch (ArrayIndexOutOfBoundsException var8) {
         var8.printStackTrace();
         throw new ArrayIndexOutOfBoundsException(
            "Column Position Out of Bound! Please correct the same and restart the Bulk Operation... Invalid Column Position :: " + columnPosition
         );
      }

      if (actualPosition <= this.rowLvlByteValues.length && actualPosition >= 1) {
         this.checkForInterrupt();
         if (this.tableDef != null) {
            String columnName = this.colNames.get(columnPosition - 1);
            this.validateAllowedValues(this.tableDef.getColumnDefinitionByName(columnName), value);
            String datatype = this.bulkInsertObject.getColTypeNames().get(actualPosition - 1);
            if (DataTypeUtil.isUDT(datatype)) {
               if (!DataTypeManager.getDataTypeDefinition(datatype).getMeta().processInput()) {
                  return;
               }

               try {
                  value = DTTransformationUtil.transform(this.tableName, columnName, value, datatype, this.dbName);
               } catch (Exception var7) {
                  throw new SQLException("Exception while transforming data." + var7);
               }
            }

            if (this.isJsondc) {
               int physicalColumnIndex = this.recomputedIndex.length - (this.colNames.size() - this.bulkInsertObject.getColNames().size());
               if (actualPosition == physicalColumnIndex && this.dbAdapter.getDCAdapter(this.tableDef.getDynamicColumnType()) != null) {
                  value = this.dbAdapter
                     .getDCAdapter(this.tableDef.getDynamicColumnType())
                     .getModifiedObjectForDynamicColumn(this.rowLvlByteValues[actualPosition - 1], columnName, value);
               }
            }
         }

         this.rowLvlByteValues[actualPosition - 1] = value;
      } else {
         throw new ArrayIndexOutOfBoundsException(
            "Column Position Out of Bound! Please correct the same and restart the Bulk Operation... Invalid Column Position :: " + actualPosition
         );
      }
   }

   private int getActualColumnPosition(int columnPosition) throws Exception {
      return this.recomputedIndex[columnPosition - 1];
   }

   public void flush() throws Exception {
      this.checkForInterrupt();
      this.bulkHalt = Boolean.FALSE;

      try {
         if (!this.initStream && this.fillUvg) {
            this.checkStream();
         }

         if (!this.initStream) {
            LOGGER.log(Level.WARNING, "Cannot call flush() without adding any rows!!!");
            throw new IOException("No Rows added!!! Hence cannot call flush()...");
         }

         while (!this.bulkInsertObject.isReadyToWrite() && this.isFirstRow) {
            Thread.sleep(100L);
            LOGGER.fine("Waiting for readyToWrite !" + this.getTableName());
         }

         this.isFirstRow = Boolean.FALSE;
         if (this.fillUvg) {
            for (String columnName : this.map.keySet()) {
               if (null != this.rowLvlByteValues[this.colNames.indexOf(columnName)]) {
                  LOGGER.log(Level.WARNING, "Cannot set value for an UVG column!!! Replacing with UVG value.");
               }

               this.rowLvlByteValues[this.colNames.indexOf(columnName)] = this.map.get(columnName).nextValue();
            }
         }

         if (this.arrayNotEmpty()) {
            this.counter++;
            this.empty = false;
            LOGGER.log(Level.FINE, "Table :: [{0}], Row :: [{1}] ", new Object[]{this.tableName, Arrays.asList(this.rowLvlByteValues)});
            this.dbAdapter.addBatch(this.rowLvlByteValues, this);
            this.resetValues();
            this.lastWrite = Calendar.getInstance().getTimeInMillis();
            this.bulkHalt = Boolean.TRUE;
            return;
         }

         this.empty = true;
      } catch (InterruptedException var4) {
         var4.printStackTrace();
         throw var4;
      } catch (IOException var5) {
         if (!var5.getMessage().toLowerCase().contains("read end dead")) {
            var5.printStackTrace();
            throw var5;
         }

         LOGGER.log(Level.INFO, "Source closed abruptly!!! Source >>> ");
         var5.printStackTrace();
      } catch (SQLException var6) {
         var6.printStackTrace();
         throw var6;
      }
   }

   private boolean arrayNotEmpty() {
      int nullCounter = 0;
      if (null != this.rowLvlByteValues) {
         for (Object obj : this.rowLvlByteValues) {
            if (null == obj) {
               nullCounter++;
            }
         }

         if (nullCounter != this.rowLvlByteValues.length) {
            return true;
         }
      }

      LOGGER.log(Level.INFO, "Row contains only NULL! Hence ignored.");
      return false;
   }

   @Override
   public void close() throws Exception {
      this.close(false);
   }

   private void close(boolean forceClose) throws Exception {
      try {
         this.checkForInterrupt();
         if (this.empty && this.isFlushed.get()) {
            if (this.initStream) {
               throw new IOException("Row(s) not flushed!!! Use forceClose() instead! BulkLoad Operation Incomplete!!!");
            }

            LOGGER.log(Level.INFO, "No row(s) added... and flush not invoked!!!");
         } else {
            if (this.empty && !this.isFlushed.get()) {
               this.dbAdapter.closeBulkInsertObject(this);
               throw new IOException("Row(s) not flushed!!! Use forceClose() instead! BulkLoad Operation Incomplete!!!");
            }

            if (!this.empty) {
               this.dbAdapter.closeBulkInsertObject(this);
               this.bulkHalt = Boolean.FALSE;
               LOGGER.log(Level.FINE, "DataBufferStream closed!!!");
               this.empty = true;
            }
         }

         LOGGER.fine("forceClose :: " + forceClose + " :: " + this.getTableName());
         LOGGER.fine("isFlushed :: " + this.isFlushed.get() + " :: " + this.getTableName());
         if (!forceClose) {
            while (!this.isFlushed.get()) {
               LOGGER.fine("Waiting for isFlushed !" + this.getTableName());
               if (null != this.error) {
                  SQLException sqe = new SQLException(this.error.getMessage());
                  sqe.initCause(this.error);
                  throw sqe;
               }

               Thread.sleep(100L);
            }
         }
      } finally {
         if (null != this.bulkInsertObject) {
            this.getBulkInsertObject().exceptionCaused.getAndSet(true);
         }

         this.closeConnection();
         if (this.initStream) {
            this.t1.cancel();
         }

         LOGGER.log(Level.FINE, "*********************************************************************************************************************");
      }

      LOGGER.fine(" Is BIO NULL :: " + (null == this.bulkInsertObject));
      if (null != this.bulkInsertObject && null != this.bulkInsertObject.getError()) {
         LOGGER.info("Stored Exception Thrown From BulkLoad :: ");
         throw this.bulkInsertObject.getError();
      } else {
         LOGGER.fine("Exception Object is empty!!! :: [" + this.getTableName() + "]");
      }
   }

   public void forceClose() throws Exception {
      this.close(true);
   }

   private void closeConnection() throws SQLException {
      if (null != this.getConnection()) {
         if (this.isConnectionCreated) {
            this.getConnection().close();
            LOGGER.log(Level.INFO, "*** Connection Closed [{0}] ***", this.tableName);
         } else {
            LOGGER.log(Level.INFO, "*** Connection will not be closed by BulkLoad [{0}] ***", this.tableName);
         }
      } else {
         LOGGER.log(Level.INFO, "Stream Already Closed");
         Thread.dumpStack();
      }
   }

   private void checkForInterrupt() throws Exception {
      if (this.timerHaltInvoked) {
         throw new Exception("Timer Interrupted!!! Timeout exceeded : " + this.idleTimeOutInSecs + " secs");
      }
   }

   public void setInt(int columnPosition, Integer value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(columnPosition, value);
      }
   }

   public void setInt(String columnName, Integer value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(this.indexCheck(columnName), value);
      }
   }

   public void setLong(int columnPosition, Long value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(columnPosition, value);
      }
   }

   public void setLong(String columnName, Long value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(this.indexCheck(columnName), value);
      }
   }

   public void setDecimal(int columnPosition, BigDecimal value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(columnPosition, value);
      }
   }

   public void setDecimal(String columnName, BigDecimal value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(this.indexCheck(columnName), value);
      }
   }

   public void setTinyInt(int columnPosition, Short value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(columnPosition, value);
      }
   }

   public void setTinyInt(String columnName, Short value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(this.indexCheck(columnName), value);
      }
   }

   public void setInputStream(int columnPosition, InputStream value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(columnPosition, value);
      }
   }

   public void setInputStream(String columnName, InputStream value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(this.indexCheck(columnName), value);
      }
   }

   public void setObject(int columnPosition, Object value) throws Exception {
      this.checkStream();
      if (null != value) {
         if (this.check) {
            this.bulkInsertObject.checkDataType(this.getActualColumnPosition(columnPosition), value);
         }

         this.writeData(columnPosition, value);
      }
   }

   public void setObject(String columnName, Object value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.indexCheck(columnName);
         if (this.check) {
            this.bulkInsertObject.checkDataType(this.getActualColumnPosition(this.index), value);
         }

         this.writeData(this.index, value);
      }
   }

   public void setBoolean(int columnPosition, Boolean value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(columnPosition, value);
      }
   }

   public void setBoolean(String columnName, Boolean value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(this.indexCheck(columnName), value);
      }
   }

   public void setBytes(int columnPosition, byte[] value) throws Exception {
      this.checkStream();
      if (null != value) {
         if (this.check) {
            this.bulkInsertObject.checkDataType(columnPosition, value);
         }

         this.writeData(columnPosition, value);
      }
   }

   public void setBytes(String columnName, byte[] value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.indexCheck(columnName);
         if (this.check) {
            this.bulkInsertObject.checkDataType(this.index, value);
         }

         this.writeData(this.index, value);
      }
   }

   public void setDate(int columnPosition, Date value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(columnPosition, value);
      }
   }

   public void setDate(String columnName, Date value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(this.indexCheck(columnName), value);
      }
   }

   public void setTime(int columnPosition, Time value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(columnPosition, value);
      }
   }

   public void setTime(String columnName, Time value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(this.indexCheck(columnName), value);
      }
   }

   public void setDouble(int columnPosition, Double value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(columnPosition, value);
      }
   }

   public void setDouble(String columnName, Double value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(this.indexCheck(columnName), value);
      }
   }

   public void setFloat(int columnPosition, Float value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(columnPosition, value);
      }
   }

   public void setFloat(String columnName, Float value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(this.indexCheck(columnName), value);
      }
   }

   public void setString(int columnPosition, String value) throws Exception {
      this.checkStream();
      if (null != value) {
         if (this.check) {
            this.bulkInsertObject.checkDataType(columnPosition, value);
         }

         this.writeData(columnPosition, value);
      }
   }

   public void setString(String columnName, String value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.indexCheck(columnName);
         if (this.check) {
            this.bulkInsertObject.checkDataType(this.index, value);
         }

         this.writeData(this.index, value);
      }
   }

   public void setTimeStamp(int columnPosition, Timestamp value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(columnPosition, value);
      }
   }

   public void setTimeStamp(String columnName, Timestamp value) throws Exception {
      this.checkStream();
      if (null != value) {
         this.writeData(this.indexCheck(columnName), value);
      }
   }

   private int getIndex(List<String> colNames, String colName) {
      int indexOfCol = 0;

      for (int i = 0; i < colNames.size(); i++) {
         if (colNames.get(i).equalsIgnoreCase(colName)) {
            indexOfCol = i + 1;
            break;
         }
      }

      return indexOfCol;
   }

   private int indexCheck(String columnName) throws Exception {
      if (this.tableDef != null) {
         this.index = this.colNames.indexOf(columnName) + 1;
      } else {
         this.index = this.getIndex(this.bulkInsertObject.getColNames(), columnName);
      }

      if (this.index == 0) {
         throw new ArrayIndexOutOfBoundsException(
            "Column index out of bound for Column: " + columnName + " in table: " + this.tableName + ". Please check whether such a column exist & it's index"
         );
      } else {
         return this.index;
      }
   }

   public int getBuffersize() {
      return this.sizeOfBufferInMB;
   }

   public BulkInsertObject getBulkInsertObject() {
      return this.bulkInsertObject;
   }

   public Connection getConnection() throws SQLException {
      return this.connection;
   }

   public String getTableName() {
      return this.tableName;
   }

   public boolean isDataCheckEnabled() {
      return this.check;
   }

   public void setCloseKey(Boolean keyOpen) {
      this.keyOpen = keyOpen;
   }

   public boolean canCloseKey() {
      return this.keyOpen;
   }

   private void validateAllowedValues(ColumnDefinition colDefn, Object value) throws MetaDataException {
      AllowedValues allowedVal = colDefn.getAllowedValues();
      if (null != allowedVal) {
         allowedVal.validateInput(MetaDataUtil.convert(String.valueOf(value), colDefn.getDataType()));
      }
   }

   public int[] getRecomputedIndices() {
      return this.recomputedIndex;
   }

   public void setRecomputedIndices(int[] recomputedIndices) {
      this.recomputedIndex = recomputedIndices;
   }

   class BulkExecutor implements Callable<Boolean> {
      BulkLoad bulk;

      public BulkExecutor(BulkLoad bulk) {
         this.bulk = bulk;
      }

      public Boolean call() throws Exception {
         try {
            BulkLoad.LOGGER.log(Level.FINE, "TableName :: [{0}]", BulkLoad.this.getTableName());
            BulkLoad.LOGGER.log(Level.FINE, "Column Names :: [{0}]", this.bulk.bulkInsertObject.getColNames().toString());
            BulkLoad.LOGGER.log(Level.FINE, "Concurrent load started");
            this.bulk.dbAdapter.execBulk(this.bulk);
            this.bulk.isFlushed.getAndSet(true);
            BulkLoad.LOGGER.fine("isFlushed set!!!" + this.bulk.isFlushed.get() + " :: " + this.bulk.getTableName());
         } catch (Throwable var3) {
            SQLException sqe = new SQLException(var3.getMessage());
            sqe.initCause(var3);
            this.bulk.error = var3;
            this.bulk.getBulkInsertObject().exceptionCaused.getAndSet(true);
            throw sqe;
         }

         return true;
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public Object call() throws Exception {
         return this.call();
      }
   }

   class HaltTask extends TimerTask {
      BulkLoad bulk = null;

      HaltTask(BulkLoad bulk) {
         this.bulk = bulk;
      }

      @Override
      public void run() {
         try {
            if (Calendar.getInstance().getTimeInMillis() - BulkLoad.this.lastWrite > BulkLoad.this.idleTimeOutInSecs * 1000 && this.bulk.bulkHalt) {
               BulkLoad.LOGGER.log(Level.INFO, "Inside TimeOut Check! " + this.bulk.getTableName());
               this.bulk.dbAdapter.closeBulkInsertObject(this.bulk);

               for (int i = 0; i < BulkLoad.this.rowLvlByteValues.length; i++) {
                  BulkLoad.this.rowLvlByteValues[i] = null;
               }

               this.bulk.getBulkInsertObject().exceptionCaused.getAndSet(true);
               BulkLoad.this.closeConnection();
               BulkLoad.this.t1.cancel();
               this.bulk.timerHaltInvoked = Boolean.TRUE;
               BulkLoad.LOGGER.log(Level.INFO, "Terminating BulkLoad Operations!!!");
            }
         } catch (Exception var2) {
            this.bulk.getBulkInsertObject().exceptionCaused.getAndSet(true);
            var2.printStackTrace();
         }
      }
   }
}
