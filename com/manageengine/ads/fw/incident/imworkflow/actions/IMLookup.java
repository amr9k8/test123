package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.io.BufferedReader;
import java.io.File;
import java.nio.charset.Charset;
import java.nio.charset.MalformedInputException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.json.JSONObject;

public class IMLookup extends IMBlockAction {
   @Override
   protected void execute(HashMap input, Properties status) {
      try {
         String delimiterStr = (String)input.get("delimiter");
         String csvWithoutFilePath = (String)input.get("csvFile");
         String csvFilePath = System.getProperty("server.dir")
            + File.separator
            + "data"
            + File.separator
            + "imworkflow"
            + File.separator
            + "script"
            + File.separator
            + csvWithoutFilePath;
         String matchedField = (String)input.get("matchedField");
         JSONObject log = new JSONObject((String)input.get("log"));
         JSONObject columnToSelect = new JSONObject((String)input.get("columnToSelect"));
         String matchedFiledDisplayName = (String)input.get("matchedFieldKey");
         String encoding = (String)input.get("encoding");
         String searchStr = "";
         if (matchedField.equalsIgnoreCase("LOGTYPE")) {
            if (JSONUtil.hasCaseInsensitive(log, "FIM") && JSONUtil.getStringCaseInsensitive(log, "FIM").length() > 0) {
               searchStr = JSONUtil.getStringCaseInsensitive(log, "FIM");
            } else if (JSONUtil.hasCaseInsensitive(log, "HOSTTYPE") && JSONUtil.getStringCaseInsensitive(log, "HOSTTYPE").length() > 0) {
               searchStr = JSONUtil.getStringCaseInsensitive(log, "HOSTTYPE");
            } else if (JSONUtil.hasCaseInsensitive(log, "FORMATID") && JSONUtil.getStringCaseInsensitive(log, "FORMATID").length() > 0) {
               searchStr = JSONUtil.getStringCaseInsensitive(log, "FORMATID");
            } else {
               searchStr = matchedField;
            }
         } else if (matchedField.equalsIgnoreCase("SERVICENAME")) {
            if (JSONUtil.hasCaseInsensitive(log, "SERVICENAME") && JSONUtil.getStringCaseInsensitive(log, "SERVICENAME").length() > 0) {
               searchStr = JSONUtil.getStringCaseInsensitive(log, "SERVICENAME");
            } else if (JSONUtil.hasCaseInsensitive(log, "SERVICE_NAME") && JSONUtil.getStringCaseInsensitive(log, "SERVICE_NAME").length() > 0) {
               searchStr = JSONUtil.getStringCaseInsensitive(log, "SERVICE_NAME");
            } else {
               searchStr = matchedField;
            }
         } else if (matchedField.equalsIgnoreCase("SEVERITY")) {
            String severity = null;
            String hostType = null;
            String formatID = null;
            if (JSONUtil.hasCaseInsensitive(log, "SEVERITY") && JSONUtil.getStringCaseInsensitive(log, "SEVERITY").length() > 0) {
               severity = JSONUtil.getStringCaseInsensitive(log, "SEVERITY");
            }

            if (JSONUtil.hasCaseInsensitive(log, "FORMATID") && JSONUtil.getStringCaseInsensitive(log, "FORMATID").length() > 0) {
               formatID = JSONUtil.getStringCaseInsensitive(log, "FORMATID");
            }

            if (JSONUtil.hasCaseInsensitive(log, "HOSTTYPE") && JSONUtil.getStringCaseInsensitive(log, "HOSTTYPE").length() > 0) {
               hostType = JSONUtil.getStringCaseInsensitive(log, "HOSTTYPE");
            }

            searchStr = IMUtil.getSeverityString(severity, hostType, formatID);
         } else if (JSONUtil.hasCaseInsensitive(log, matchedField) && JSONUtil.getStringCaseInsensitive(log, matchedField).length() > 0) {
            searchStr = JSONUtil.getStringCaseInsensitive(log, matchedField);
         } else {
            if (matchedFiledDisplayName.equals(matchedField)) {
               status.put("status", "true");
               status.put("statusInternal", "false");
               this.addExecutionAudit(3, rb.handleGetObject("ads.incident_workflow.invalid_field", new String[]{matchedFiledDisplayName}));
               return;
            }

            searchStr = matchedField;
         }

         matchedFiledDisplayName = rb.getString(matchedFiledDisplayName);
         boolean isCsvHeader = columnToSelect.optString("RADIO").equals("header");

         try {
            BufferedReader reader = Files.newBufferedReader(Paths.get(csvFilePath), Charset.forName(encoding));
            CSVParser csvParser = null;
            String csvHeader = "";
            Integer columnNumber = -1;
            String columnNumberString = columnToSelect.optString("columnNumberText", null);
            if (isCsvHeader) {
               csvHeader = columnToSelect.optString("headerText", null);
               csvParser = new CSVParser(reader, CSVFormat.DEFAULT.withQuote('"').withFirstRecordAsHeader().withIgnoreHeaderCase().withTrim());
            } else {
               columnNumber = Integer.parseInt(columnNumberString) - 1;
               csvParser = new CSVParser(reader, CSVFormat.DEFAULT);
            }

            boolean matchFound = false;

            for (CSVRecord record : csvParser) {
               try {
                  new String();
                  String e;
                  if (isCsvHeader) {
                     e = record.get(csvHeader);
                  } else {
                     e = record.get(columnNumber);
                  }

                  if (e.equalsIgnoreCase(searchStr)) {
                     matchFound = true;
                     status.put("status", "true");
                     status.put("statusInternal", "true");
                     this.addExecutionAudit(
                        2, rb.handleGetObject("ads.incident_workflow.field_found_in_file", new String[]{searchStr, matchedFiledDisplayName})
                     );
                     break;
                  }
               } catch (Exception var22) {
                  status.put("status", "false");
                  if (isCsvHeader) {
                     this.addExecutionAudit(3, rb.handleGetObject("ads.incident_workflow.invalid_header", new String[]{csvHeader}));
                     break;
                  }

                  this.addExecutionAudit(3, rb.handleGetObject("ads.incident_workflow.invalid_col_number", new String[]{columnNumberString}));
                  break;
               }
            }

            reader.close();
            if (!matchFound) {
               status.put("status", "true");
               status.put("statusInternal", "false");
               this.addExecutionAudit(
                  3, rb.handleGetObject("ads.incident_workflow.could_not_find_field_in_file", new String[]{searchStr, matchedFiledDisplayName})
               );
            }
         } catch (RuntimeException var23) {
            logger.log(Level.INFO, "", (Throwable)var23);
            status.put("status", "false");
            if (var23.getCause() instanceof MalformedInputException) {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_in_encoding_occured"));
            } else {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + " " + var23.getMessage());
            }
         }
      } catch (MalformedInputException var24) {
         status.put("status", "false");
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_in_encoding_occured"));
      } catch (Exception var25) {
         logger.log(Level.INFO, "", (Throwable)var25);
         status.put("status", "false");
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + " " + var25.getMessage());
      }
   }
}
