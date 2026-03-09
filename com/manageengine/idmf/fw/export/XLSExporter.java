package com.manageengine.idmf.fw.export;

import java.io.OutputStream;
import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFRow;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;

public class XLSExporter extends IDMReportExporter {
   public int sheetItr = 0;
   private int rowItr = 0;
   private HSSFWorkbook workbook;
   private HSSFSheet excelSheet;

   @Override
   public void onStart(IDMReportExporter.ExportConfig exporter) throws Exception {
      super.onStart(exporter);
      this.workbook = new HSSFWorkbook();
      this.workbook.createSheet("Sheet " + this.sheetItr);
      this.excelSheet = this.workbook.getSheet("Sheet " + this.sheetItr);
      HSSFRow row = this.excelSheet.createRow(this.rowItr % 65530);

      for (int i = 0; i < exporter.exportReportColumns.length(); i++) {
         HSSFCell cell = row.createCell(i);
         cell.setCellValue(this.rb.getString(exporter.exportReportColumns.getJSONObject(i).getString("FIELD_DISPLAY_NAME")));
      }
   }

   @Override
   public void onNext(Object[] values) throws Exception {
      super.onNext(values);
      String[] customValues = this.handleData(values);
      this.rowItr++;
      HSSFRow row = this.excelSheet.createRow(this.rowItr);

      for (int i = 0; i < customValues.length; i++) {
         HSSFCell cell = row.createCell(i);
         cell.setCellValue(customValues[i]);
      }

      if (this.rowItr == 65530) {
         this.rowItr = 0;
         this.workbook.createSheet("Sheet " + ++this.sheetItr);
         this.excelSheet = this.workbook.getSheet("Sheet " + this.sheetItr);
         HSSFRow headerRow = this.excelSheet.createRow(0);

         for (int i = 0; i < this.exporter.exportReportColumns.length(); i++) {
            HSSFCell cell = headerRow.createCell(i);
            cell.setCellValue(this.exporter.exportReportColumns.getJSONObject(i).getString("FIELD_DISPLAY_NAME"));
         }
      }
   }

   @Override
   public void onComplete() throws Exception {
      OutputStream os = null;

      try {
         if (this.exporter.isPasswordProtected) {
            ZipOutputStream zos = new ZipOutputStream(this.exporter.getOutputStream(), this.exporter.getPassword().toCharArray());
            zos.putNextEntry(
               IDMExportUtil.getZipParams(this.exporter.getReportName(), this.exporter.getPassword(), this.exporter.exportType.getFileExtension())
            );
            os = zos;
         } else {
            os = this.exporter.getOutputStream();
         }

         this.workbook.write(os);
      } catch (Exception var6) {
         var6.printStackTrace();
      } finally {
         this.safeClose(os);
      }

      super.onComplete();
   }
}
