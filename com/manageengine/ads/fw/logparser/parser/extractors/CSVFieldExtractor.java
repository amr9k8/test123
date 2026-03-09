package com.manageengine.ads.fw.logparser.parser.extractors;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

public class CSVFieldExtractor extends BaseFieldExtractor {
   private final CSVRecord headerRecord;

   public CSVFieldExtractor(Long formatId, String headerLine) throws IOException {
      super(formatId);
      CSVParser csvHeader = CSVParser.parse(headerLine, CSVFormat.EXCEL);
      List<CSVRecord> headerList = csvHeader.getRecords();
      if (headerList.size() > 0) {
         this.headerRecord = headerList.get(0);
      } else {
         this.headerRecord = null;
      }
   }

   @Override
   public HashMap<String, Object> getFieldsAsMap(String line) throws Exception {
      HashMap<String, Object> fields = new HashMap<>();
      if (this.headerRecord == null) {
         return fields;
      } else {
         for (CSVRecord csvRecord : CSVParser.parse(line, CSVFormat.EXCEL)) {
            for (int i = 0; i < this.headerRecord.size(); i++) {
               fields.put(this.headerRecord.get(i), csvRecord.get(i));
            }
         }

         return fields;
      }
   }
}
