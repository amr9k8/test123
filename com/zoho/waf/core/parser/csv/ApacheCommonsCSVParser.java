package com.zoho.waf.core.parser.csv;

import com.zoho.waf.core.parser.CsvParser;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

public class ApacheCommonsCSVParser extends CsvParser {
   private static final String LF = "\"\n";
   private static final String CRLF = "\"\r\n";
   private static final String COMMA = "\",";
   private static final String TAB = "\t";
   private static final String PIPE = "\"|";
   private List<String[]> records = null;

   public ApacheCommonsCSVParser(String input) {
      super(input);
   }

   @Override
   public Object parse() throws Exception {
      String format = this.detectFormat(this.input);
      CSVFormat parsingFormat = CSVFormat.valueOf(format);
      CSVParser parser = CSVParser.parse(this.input, parsingFormat);
      List<CSVRecord> recordsList = parser.getRecords();
      if (this.records == null) {
         this.records = new ArrayList<>();
      }

      for (CSVRecord record : recordsList) {
         String[] values = new String[recordsList.get(0).size()];

         for (int i = 0; i < values.length; i++) {
            values[i] = record.get(i);
         }

         this.records.add(values);
      }

      return this;
   }

   private String detectFormat(String input) {
      if (input.contains("\"\r\n")) {
         if (input.contains("\",")) {
            return "Excel";
         }

         if (input.contains("\t")) {
            return "TDF";
         }
      } else if (input.contains("\"\n")) {
         if (input.contains("\",")) {
            return "InformixUnloadCsv";
         }

         if (input.contains("\t")) {
            if (input.contains("\"\t") && input.contains("\t\"")) {
               return "TDF";
            }

            return "MySQL";
         }

         if (input.contains("\"|")) {
            return "InformixUnload";
         }
      }

      return "Default";
   }

   @Override
   public List<String[]> getRecords() {
      return this.records;
   }
}
