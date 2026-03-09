package com.manageengine.idmf.fw.export;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.OutputStreamWriter;
import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;

public class CSVExporter extends IDMReportExporter {
   int row = 0;
   private CSVPrinter csvPrinter;
   private FileWriter fileWriter;

   @Override
   public void onStart(IDMReportExporter.ExportConfig exporter) throws Exception {
      super.onStart(exporter);
      String[] headers = new String[exporter.exportReportColumns.length()];

      for (int i = 0; i < exporter.exportReportColumns.length(); i++) {
         headers[i] = this.rb.getString(exporter.exportReportColumns.getJSONObject(i).getString("FIELD_DISPLAY_NAME"));
      }

      BufferedWriter bufferedWriter;
      if (exporter.isPasswordProtected) {
         ZipOutputStream zos = new ZipOutputStream(exporter.getOutputStream(), exporter.getPassword().toCharArray());
         zos.putNextEntry(IDMExportUtil.getZipParams(exporter.getReportName(), exporter.getPassword(), exporter.exportType.getFileExtension()));
         bufferedWriter = new BufferedWriter(new OutputStreamWriter(zos));
      } else {
         bufferedWriter = new BufferedWriter(new OutputStreamWriter(exporter.getOutputStream()));
      }

      this.csvPrinter = new CSVPrinter(bufferedWriter, CSVFormat.EXCEL.withHeader(headers));
   }

   @Override
   public void onNext(Object[] values) throws Exception {
      super.onNext(values);
      String[] customValues = this.handleData(values);
      this.csvPrinter.printRecord(customValues);
      this.row++;
   }

   @Override
   public void onComplete() throws Exception {
      this.safeClose(this.fileWriter);
      this.safeClose(this.csvPrinter);
      super.onComplete();
   }
}
