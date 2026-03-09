package com.manageengine.idmf.fw.export;

import com.google.api.client.repackaged.org.apache.commons.codec.binary.Base64;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.awt.Color;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Logger;
import net.sf.jasperreports.engine.base.JRBaseBox;
import net.sf.jasperreports.engine.design.JRDesignBand;
import net.sf.jasperreports.engine.design.JRDesignExpression;
import net.sf.jasperreports.engine.design.JRDesignField;
import net.sf.jasperreports.engine.design.JRDesignReportFont;
import net.sf.jasperreports.engine.design.JRDesignStaticText;
import net.sf.jasperreports.engine.design.JRDesignTextField;
import net.sf.jasperreports.engine.design.JasperDesign;
import org.apache.batik.transcoder.Transcoder;
import org.apache.batik.transcoder.TranscoderInput;
import org.apache.batik.transcoder.TranscoderOutput;
import org.apache.batik.transcoder.image.JPEGTranscoder;
import org.apache.commons.io.IOUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class JRDesignUtil {
   private static final Logger LOGGER = Logger.getLogger(PDFExporter.class.getName());
   public static final int DEFAULT_TABLE_HEADER_WIDTH = 535;
   public static final int DEFAULT_PDF_MARGIN = 30;
   public static final int DEFAULT_PDF_WIDTH = 595;
   public static final int DEFAULT_COLUMN_PADDING = 5;

   public static LinkedHashMap<Integer, Integer> calculateWidth(JSONArray exportColumns, int fontSize, ArrayList<String[]> vals) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      LinkedHashMap<Integer, Integer> columnIndexVsWidth = new LinkedHashMap<>();
      int minWidthForColumn = 535 / exportColumns.length();
      minWidthForColumn = minWidthForColumn < 100 ? 100 : minWidthForColumn;

      for (int i = 0; i < exportColumns.length(); i++) {
         JSONObject exportColumn = exportColumns.getJSONObject(i);
         int predictedColLength = getWidthForText(rb.getString(exportColumn.getString("FIELD_DISPLAY_NAME")), fontSize);
         int avgLength = 0;

         for (String[] val : vals) {
            if (val[i] != null) {
               avgLength += getWidthForText(val[i], fontSize);
            }
         }

         avgLength /= vals.size();
         predictedColLength = predictedColLength > minWidthForColumn ? predictedColLength : minWidthForColumn;
         if (avgLength > predictedColLength) {
            predictedColLength += (avgLength - predictedColLength) * 150 / avgLength;
         }

         columnIndexVsWidth.put(i, predictedColLength);
      }

      return columnIndexVsWidth;
   }

   public static int getWidthForText(String text, int fontSize) {
      return getWidthForLength(text.length(), fontSize);
   }

   public static int getWidthForLength(int length, int fontSize) {
      switch (fontSize) {
         case 9:
            return (int)(length * 5.5);
         case 10:
            return (int)(length * 8.2);
         case 14:
            return (int)(length * 10.2);
         default:
            return (int)(length * 8.2);
      }
   }

   public static ArrayList<String> splitStrings(String string, int maxWidth, int fontSize) {
      ArrayList<String> result = new ArrayList<>();
      int maxcharsperline;
      switch (fontSize) {
         case 9:
            maxcharsperline = (int)(maxWidth / 5.5);
            break;
         case 10:
            maxcharsperline = (int)(maxWidth / 8.2);
            break;
         case 14:
         default:
            maxcharsperline = (int)(maxWidth / 10.2);
      }

      for (int itr = 0; itr < string.length(); itr += maxcharsperline) {
         result.add(string.substring(itr, Math.min(itr + maxcharsperline, string.length() - 1)));
      }

      return result;
   }

   public static int calculateTotalWidth(HashMap<Integer, Integer> colIndexVsWidth) {
      int minWidth = 535;
      int width = 0;

      for (Entry<Integer, Integer> integerIntegerEntry : colIndexVsWidth.entrySet()) {
         width += integerIntegerEntry.getValue();
      }

      return minWidth > width ? minWidth : width;
   }

   public static JRDesignStaticText getJRDesignStaticText(
      int x, int y, int width, int height, JRDesignReportFont font, Color backColor, Color foreColor, byte hAlign, byte vAlign
   ) {
      JRDesignStaticText stxt = new JRDesignStaticText();
      stxt.setX(x);
      stxt.setY(y);
      stxt.setWidth(width);
      stxt.setHeight(height);
      stxt.setMode((byte)1);
      stxt.setPositionType((byte)2);
      if (font != null) {
         stxt.setFont(font);
      } else {
         stxt.setFont(getJRDesignReportFont("SansSerif_normal", "SansSerif", 14, true, false));
      }

      stxt.setTextAlignment(hAlign);
      stxt.setVerticalAlignment(vAlign);
      if (backColor != null) {
         stxt.setBackcolor(backColor);
      }

      if (foreColor != null) {
         stxt.setForecolor(foreColor);
      }

      stxt.setPadding(5);
      return stxt;
   }

   public static JRDesignTextField getJRDesignTextField(
      int x, int y, int width, int height, JRDesignReportFont font, Color backColor, Color foreColor, byte hAlign, byte vAlign, boolean isStrech
   ) {
      JRDesignTextField textField = new JRDesignTextField();
      textField.setBlankWhenNull(true);
      textField.setX(x);
      textField.setY(y);
      textField.setWidth(width);
      textField.setHeight(height);
      textField.setMode((byte)1);
      textField.setStretchWithOverflow(true);
      if (isStrech) {
         textField.setStretchType((byte)1);
      }

      textField.setPositionType((byte)2);
      if (font != null) {
         textField.setFont(font);
      }

      if (hAlign >= 0) {
         textField.setTextAlignment(hAlign);
      }

      if (vAlign >= 0) {
         textField.setVerticalAlignment(vAlign);
      }

      if (backColor != null) {
         textField.setBackcolor(backColor);
      }

      if (foreColor != null) {
         textField.setForecolor(foreColor);
      }

      textField.setPadding(5);
      return textField;
   }

   public static void setText(JRDesignTextField textField, String text) {
      JRDesignExpression jrDesignExpression = new JRDesignExpression();
      jrDesignExpression.setValueClass(String.class);
      jrDesignExpression.setText(text);
      textField.setExpression(jrDesignExpression);
   }

   public static JRDesignReportFont getJRDesignReportFont(String name, String fontName, int size, boolean bold, boolean isDefault) {
      JRDesignReportFont font = new JRDesignReportFont();
      font.setName(name);
      font.setDefault(isDefault);
      font.setFontName(fontName);
      font.setSize(size);
      font.setBold(bold);
      font.setPdfFontName("Helvetica");
      font.setPdfEncoding("Cp1252");
      font.setPdfEmbedded(false);
      return font;
   }

   public static int fillBand(
      LinkedHashMap<Integer, Integer> columnIndexVsWidth,
      JasperDesign jasperDesign,
      JRDesignBand headerBand,
      JRDesignBand detailBand,
      IDMReportExporter.ExportConfig exporter
   ) {
      int pageWidth = 595;
      int retVal = 0;
      int x = 0;
      int normalSize = 9;

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         headerBand.setHeight(35);
         detailBand.setHeight(30);
         JRDesignReportFont columnFont = getJRDesignReportFont("SansSerif_normal", "SansSerif", normalSize, true, false);
         JRDesignReportFont normalFont = getJRDesignReportFont("SansSerif_normal", "SansSerif", normalSize, false, false);

         for (int columnItr = 0; columnItr < exporter.exportReportColumns.length(); columnItr++) {
            JSONObject exportColumn = exporter.exportReportColumns.getJSONObject(columnItr);
            int width = columnIndexVsWidth.get(columnItr);
            width += 10;
            JRDesignField field = new JRDesignField();
            field.setName(String.valueOf(columnItr));
            field.setValueClass(String.class);
            jasperDesign.addField(field);
            JRDesignStaticText txt = getJRDesignStaticText(x, 0, width, 35, columnFont, new Color(0, 0, 0), new Color(255, 255, 255), (byte)1, (byte)2);
            txt.setMode((byte)1);
            txt.setStretchType((byte)1);
            txt.setPositionType((byte)2);
            txt.setKey(String.valueOf(columnItr));
            txt.setPrintRepeatedValues(true);
            txt.setRemoveLineWhenBlank(false);
            txt.setPrintInFirstWholeBand(false);
            txt.setPrintWhenDetailOverflows(false);
            Color grey = new Color(77, 92, 100);
            JRBaseBox headerBox = new JRBaseBox();
            headerBox.setTopBorder((byte)5);
            headerBox.setTopBorderColor(grey);
            headerBox.setBottomBorder((byte)5);
            headerBox.setBottomBorderColor(grey);
            headerBox.setLeftBorder((byte)5);
            headerBox.setLeftBorderColor(grey);
            headerBox.setRightBorder((byte)5);
            headerBox.setRightBorderColor(grey);
            headerBox.setPadding(0);
            txt.setBox(headerBox);
            txt.setBackcolor(grey);
            txt.setLeftPadding(5);
            txt.setRightPadding(5);
            txt.setForecolor(Color.WHITE);
            txt.setText(rb.getString(exportColumn.getString("FIELD_DISPLAY_NAME")));
            Color lightgrey = new Color(169, 169, 169);
            JRBaseBox rowBox = new JRBaseBox();
            rowBox.setTopBorder((byte)5);
            rowBox.setTopBorderColor(lightgrey);
            rowBox.setBottomBorder((byte)5);
            rowBox.setBottomBorderColor(lightgrey);
            rowBox.setPadding(0);
            headerBand.addElement(txt);
            JRDesignTextField txtField = getJRDesignTextField(x, 0, width, 30, normalFont, new Color(255, 255, 255), new Color(0, 0, 0), (byte)1, (byte)2, true);
            JRDesignExpression exp = new JRDesignExpression();
            exp.setValueClass(String.class);
            exp.setText("$F{" + columnItr + "}");
            txtField.setBox(rowBox);
            txtField.setExpression(exp);
            detailBand.setSplitAllowed(false);
            txtField.setPrintWhenDetailOverflows(true);
            txtField.setPrintRepeatedValues(true);
            txtField.setPrintInFirstWholeBand(true);
            txtField.setRightPadding(5);
            txtField.setLeftPadding(5);
            detailBand.addElement(txtField);
            retVal += width;
            x += width;
         }
      } catch (Exception var23) {
         var23.printStackTrace();
      }

      return pageWidth > retVal ? pageWidth : retVal;
   }

   public static String getBase64Image(String imagePath) {
      String encodeImg = "";

      try {
         File image = new File(imagePath);
         if (image.exists()) {
            InputStream fis = new FileInputStream(image);
            byte[] imgByte = IOUtils.toByteArray(fis);
            byte[] encodedImage = Base64.encodeBase64(imgByte);
            encodeImg = new String(encodedImage);
            DBUtil.safeClose(fis);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return encodeImg;
   }

   public static String exportSVGAsImage(String svg, Long jobId) {
      String result = null;
      if (svg != null) {
         FileOutputStream fos = null;

         try {
            Transcoder transcoder = new JPEGTranscoder();
            StringReader svgStringReader = new StringReader(
               svg.replace("â\u0080¦", "...")
                  .replace("rgba(249, 249, 249, .85)", "none")
                  .replace("rgba(192,192,192,0.0001)", "none")
                  .replace("clip-path=\"url(", "clip-path-dummy=\"url(")
                  .replace("clip-path='url(", "clip-path-dummy='url(")
                  .replace("â\u0080", "")
            );
            TranscoderInput transcoderInput = new TranscoderInput(svgStringReader);
            String basePath = new File(IDMExportHandler.getBasePath()).getPath();
            String fileStoragePath = basePath + File.separator + "export_temp" + File.separator + jobId.toString();
            String file = fileStoragePath + File.separator + "chart_" + UUID.randomUUID() + ".jpg";
            if (!new File(fileStoragePath).exists()) {
               new File(fileStoragePath).mkdirs();
            }

            if (!new File(file).exists()) {
               new File(file).createNewFile();
            }

            fos = new FileOutputStream(file);
            TranscoderOutput transcoderOutput = new TranscoderOutput(fos);
            transcoder.transcode(transcoderInput, transcoderOutput);
            result = file;
            svgStringReader.close();
         } catch (Exception var14) {
            var14.printStackTrace();
         } finally {
            DBUtil.safeClose(fos);
         }
      }

      return result;
   }
}
