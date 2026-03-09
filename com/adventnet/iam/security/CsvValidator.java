package com.adventnet.iam.security;

import com.adventnet.iam.parser.Parser;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

public class CsvValidator extends DataFormatValidator {
   private static final Logger LOGGER = Logger.getLogger(CsvValidator.class.getName());
   private CSVRecord csvRecord = null;
   public static final List<String> CSV_SUPPORTED_FORMATS = new ArrayList<>(
      Arrays.asList("Default", "Excel", "InformixUnload", "InformixUnloadCsv", "MySQL", "RFC4180", "TDF")
   );
   private static final Pattern CSV_EMPTY_ALLOWED_CHECK_PATTERN = Pattern.compile("^(Excel|RFC4180|MySQL)$");
   private List<String> csv_Header_List = null;
   private List<String> csv_Header_List_without_double_quote = null;
   private List<LinkedList<String>> validCSVRecords = null;
   private CSVFormat csvFormat = null;
   private String recordSeperator = null;
   private String delimiter = null;
   private List<String> csvParsedKeySet = null;
   private static final char COMMENT = '#';

   CsvValidator parseAndValidateCSVFormat(String paramName, String parameterValue, TemplateRule templateRule, String csvFormatFromConf, boolean allowEmptyValue) throws IOException {
      this.csv_Header_List = new ArrayList<>();
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      this.validCSVRecords = new LinkedList<>();
      this.csvFormat = CSVFormat.valueOf(csvFormatFromConf);
      char delimiterChar = this.csvFormat.getDelimiter();
      this.csvFormat = this.csvFormat.withCommentMarker('#');
      this.recordSeperator = parameterValue.contains(this.csvFormat.getRecordSeparator()) ? this.csvFormat.getRecordSeparator() : "\n";
      this.delimiter = String.valueOf(delimiterChar);
      String csv_Header_String = parameterValue.trim().split(this.recordSeperator, 2)[0];
      if (csv_Header_String.indexOf(delimiterChar) == -1) {
         LOGGER.log(
            Level.SEVERE, "CSV content is not matching as per the mentioned Format : {0} , kindly provide the proper format ", new Object[]{csvFormatFromConf}
         );
         throw new IAMSecurityException("CSV PARSE ERROR");
      } else {
         String[] splitHeaderByDelimiter = null;
         if ("informixunload".equalsIgnoreCase(csvFormatFromConf)) {
            splitHeaderByDelimiter = csv_Header_String.split("\\" + this.delimiter);
         } else {
            splitHeaderByDelimiter = csv_Header_String.split(this.delimiter);
         }

         this.csv_Header_List = Arrays.asList(splitHeaderByDelimiter);
         this.csv_Header_List_without_double_quote = new LinkedList<>();

         for (String csvHeader : this.csv_Header_List) {
            this.csv_Header_List_without_double_quote.add(this.removeQuoteChar(csvHeader));
         }

         List<String> csv_Header_List_Temp = new LinkedList<>();

         for (ParameterRule csvParameterRule : templateRule.getTemplateKeyRule().values()) {
            String KeyNameFromRule = csvParameterRule.getParamName();
            if (!csv_Header_List_Temp.contains(KeyNameFromRule) && this.csv_Header_List_without_double_quote.contains(KeyNameFromRule)) {
               csv_Header_List_Temp.add(KeyNameFromRule);
            }
         }

         for (ParameterRule csvParameterRulex : templateRule.getTemplateParamInRegexRule().values()) {
            int noOfOccurance = 0;

            for (String CSVHeader : this.csv_Header_List_without_double_quote) {
               if (!csv_Header_List_Temp.contains(CSVHeader)
                  && (
                     SecurityUtil.matchPattern(CSVHeader, csvParameterRulex.getParamName(), (SecurityRequestWrapper)request)
                        || SecurityUtil.matchPattern(this.removeQuoteChar(CSVHeader), csvParameterRulex.getParamName(), (SecurityRequestWrapper)request)
                  )) {
                  csv_Header_List_Temp.add(CSVHeader);
                  noOfOccurance++;
               }
            }

            templateRule.validateNoOfOccurence(noOfOccurance, csvParameterRulex, request, templateRule.getTemplateName());
         }

         if (csv_Header_List_Temp.size() == this.csv_Header_List.size()) {
            this.csvFormat = this.csvFormat.withFirstRecordAsHeader();
            LOGGER.log(Level.INFO, " CSV Header Record Validated ");
            CSVParser var22 = null;
            var22 = Parser.parseCSV(parameterValue.trim(), this.csvFormat);
            Iterator var25 = var22.iterator();
            int var27 = this.csv_Header_List.size();

            try {
               this.csvParsedKeySet = new LinkedList<>();
               LinkedList<String> individualValidRecords = new LinkedList<>();
               this.validCSVRecords.add((LinkedList<String>)this.csv_Header_List_without_double_quote);
               boolean emptyLinesAllowed = CSV_EMPTY_ALLOWED_CHECK_PATTERN.matcher(csvFormatFromConf).matches();

               while (var25.hasNext()) {
                  this.csvRecord = (CSVRecord)var25.next();
                  if (this.csvRecord.size() != var27) {
                     if (this.csvRecord.size() != 1) {
                        LOGGER.log(
                           Level.SEVERE,
                           "record \"{0}\" \n is invalid because it contains \"{1}\" elements ,but as per security-configuration only \"{2}\" elements are allowed per record",
                           new Object[]{this.csvRecord.toString(), this.csvRecord.size(), var27}
                        );
                        throw new IAMSecurityException("CSV PARSE ERROR");
                     }

                     if (!emptyLinesAllowed) {
                        LOGGER.log(Level.SEVERE, "empty lines or single valued records are not allowed in the \"{0}\" format ", csvFormatFromConf);
                        throw new IAMSecurityException("CSV PARSE ERROR");
                     }

                     this.validCSVRecords.add(new LinkedList<>(Arrays.asList(this.recordSeperator)));
                  } else {
                     templateRule.validateDataFormat(request, this);

                     for (int i = 0; i < var27; i++) {
                        individualValidRecords.add(this.csvRecord.get(i));
                     }

                     this.validCSVRecords.add((LinkedList<String>)individualValidRecords.clone());
                     individualValidRecords.clear();
                     this.csvParsedKeySet.clear();
                  }
               }

               return this;
            } catch (Exception var17) {
               if (this.csvRecord != null) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Exception while parsing the Record Number \"{0}\" \n {1}",
                     new Object[]{this.csvRecord.getRecordNumber(), var17.getMessage()}
                  );
               } else {
                  LOGGER.log(Level.SEVERE, "Exception while parsing the record \n {0}", var17.getMessage());
               }

               throw new IAMSecurityException("CSV PARSE ERROR");
            }
         } else {
            if (csv_Header_List_Temp.size() == 0) {
               LOGGER.log(Level.SEVERE, "First Record in the CSV File must be Header-Record. ");
            }

            LOGGER.log(
               Level.SEVERE,
               "Header set \"{0}\" do not matches with the Headers configured in security file OR format : \"{1}\" mismatches with the CSV Content ",
               new Object[]{this.csv_Header_List.toString(), csvFormatFromConf}
            );
            throw new IAMSecurityException("CSV PARSE ERROR");
         }
      }
   }

   private String removeQuoteChar(String csvHeader) {
      return csvHeader.startsWith("\"") && csvHeader.endsWith("\"") ? csvHeader.replaceAll("^\"|\"$", "") : csvHeader;
   }

   public List<LinkedList<String>> getValidCSVRecords() {
      return this.validCSVRecords;
   }

   public CSVRecord getCsvRecord() {
      return this.csvRecord;
   }

   @Override
   public String toString() {
      StringBuilder csvRecordsAsString = new StringBuilder();
      int noOfColumns = 0;
      if (this.validCSVRecords.size() <= 0) {
         return "Empty-CSV-File";
      } else {
         noOfColumns = this.validCSVRecords.get(0).size();
         String quote = String.valueOf(this.csvFormat.getQuoteCharacter());

         for (List<String> ValidRecord : this.validCSVRecords) {
            int index = 1;

            for (String columnVal : ValidRecord) {
               if (columnVal.equals(this.recordSeperator)) {
                  csvRecordsAsString.append(columnVal);
               } else {
                  csvRecordsAsString.append(quote + columnVal + quote);
                  if (index < noOfColumns) {
                     csvRecordsAsString.append(this.delimiter);
                  } else {
                     csvRecordsAsString.append(this.recordSeperator);
                  }
               }

               index++;
            }
         }

         return csvRecordsAsString.toString();
      }
   }

   @Override
   List<String> getKeySet() {
      return this.csv_Header_List_without_double_quote;
   }

   @Override
   String get(String key) {
      return this.csvRecord.get(key);
   }

   @Override
   void set(String key, String value) {
      this.csvParsedKeySet.add(key);
   }

   @Override
   boolean hasValidated(String key) {
      return this.csvParsedKeySet.contains(key);
   }

   @Override
   ZSecConstants.DataType getDataFormatType() {
      return ZSecConstants.DataType.Csv;
   }
}
