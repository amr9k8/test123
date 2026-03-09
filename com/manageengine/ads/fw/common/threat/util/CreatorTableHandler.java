package com.manageengine.ads.fw.common.threat.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;

public class CreatorTableHandler {
   private DataObject dataObject;
   private final Persistence persistence;

   public CreatorTableHandler(Persistence persistence) {
      this.persistence = persistence;
   }

   public JSONArray getFileMetaData() throws Exception {
      JSONArray fileMetaData = new JSONArray();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSThreatCreatorFileInfo"));
      selectQuery.addSelectColumn(Column.getColumn("ADSThreatCreatorFileInfo", "FILE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSThreatCreatorFileInfo", "FILE_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSThreatCreatorFileInfo", "FILE_TIME"));
      this.dataObject = this.persistence.get(selectQuery);
      if (!this.dataObject.isEmpty()) {
         Iterator rows = this.dataObject.getRows("ADSThreatCreatorFileInfo");

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            String fileName = (String)row.get("FILE_NAME");
            String fileTime = (String)row.get("FILE_TIME");
            fileMetaData.put(new JSONObject().put("name", fileName).put("time", fileTime));
         }
      }

      return fileMetaData;
   }

   public void updateFileMetaData(JSONObject fileMetaData) throws Exception {
      Iterator rows = this.dataObject.getRows("ADSThreatCreatorFileInfo");

      while (rows.hasNext()) {
         Row row = (Row)rows.next();
         String fileName = (String)row.get("FILE_NAME");
         if (fileMetaData.has(fileName)) {
            row.set("FILE_TIME", fileMetaData.get(fileName));
            this.dataObject.updateRow(row);
         }
      }

      this.persistence.update(this.dataObject);
   }
}
