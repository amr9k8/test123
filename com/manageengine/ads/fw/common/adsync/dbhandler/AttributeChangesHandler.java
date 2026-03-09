package com.manageengine.ads.fw.common.adsync.dbhandler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.adsync.querygenerator.QueryGenerator;
import com.manageengine.ads.fw.common.adsync.util.ADSyncUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Hashtable;
import java.util.Random;
import org.json.JSONObject;

public abstract class AttributeChangesHandler {
   protected String tableName;
   protected String baseTableName = null;
   protected Integer objTypeId = null;
   protected QueryGenerator queryGenerator;
   protected PrintWriter fileWriter;
   protected Long domainId;
   protected String filePath;
   protected String syncObjectType;
   protected Boolean isFullSync;
   public static final int BATCH_SIZE = 2000;

   public AttributeChangesHandler(String tableName) {
      this.tableName = tableName;
   }

   public String getTableName() {
      return this.tableName;
   }

   public void handleChanges() throws Exception {
   }

   public Boolean needTempTable() {
      return Boolean.TRUE;
   }

   public void addToTempTable(String guid, JSONObject changesRow, boolean isDeleted) {
   }

   public Hashtable getColList() {
      return null;
   }

   protected void getObjectClass(String objectTyp) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), objectTyp, 0);
      DataObject dataObject = CommonUtil.getCachedPersistence().get("ADSADSyncObjects", criteria);
      if (!dataObject.isEmpty()) {
         Row row = dataObject.getFirstRow("ADSADSyncObjects");
         this.syncObjectType = (String)row.get("OBJECT_CLASS");
      }

      if (this.syncObjectType != null) {
         this.getObjClassId();
      }
   }

   protected void getObjClassId() throws DataAccessException {
      DataObject dataObject = CommonUtil.getCachedPersistence()
         .get("ADSADObjects", new Criteria(Column.getColumn("ADSADObjects", "OBJECT_CLASS"), this.syncObjectType, 0));
      if (dataObject.isEmpty()) {
         throw new RuntimeException("entries for the given object type is empty:" + this.syncObjectType);
      } else {
         Row row = dataObject.getFirstRow("ADSADObjects");
         this.objTypeId = (Integer)row.get("OBJECT_ID");
         this.baseTableName = (String)row.get("BASE_TABLE_NAME");
      }
   }

   protected void getFileInfo(String objClass) throws IOException {
      this.queryGenerator = ADSyncUtil.getQueryGeneratorClass();
      this.filePath = this.createFile(objClass);
      OutputStreamWriter oStreamWriter = new OutputStreamWriter(new FileOutputStream(this.filePath, false), this.queryGenerator.getFileEncoding());
      this.fileWriter = new PrintWriter(oStreamWriter, false);
   }

   private String createFile(String objClass) {
      SimpleDateFormat date = new SimpleDateFormat("yyyy-MM-dd");
      String formattedDate = date.format(System.currentTimeMillis());
      String tempFilePath = System.getProperty("user.dir").replace("bin", "") + "domainContent" + File.separator + formattedDate + File.separator;
      File dir = new File(tempFilePath);
      if (!dir.exists() && !dir.mkdirs()) {
         throw new RuntimeException("not able to create directory");
      } else {
         return tempFilePath + this.domainId + "_" + objClass + "_" + Math.abs(new Random().nextLong()) + ".txt";
      }
   }
}
