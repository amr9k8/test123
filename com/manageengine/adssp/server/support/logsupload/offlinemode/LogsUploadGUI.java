package com.manageengine.adssp.server.support.logsupload.offlinemode;

import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.github.lgooddatepicker.components.DatePicker;
import com.github.lgooddatepicker.components.DatePickerSettings;
import com.manageengine.adssp.server.support.logsupload.BonitasUpload;
import com.manageengine.adssp.server.support.logsupload.LogsUploadHandler;
import com.manageengine.adssp.server.support.utils.LogsUploadUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.EventQueue;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.time.DayOfWeek;
import java.util.Calendar;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JEditorPane;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.event.HyperlinkEvent.EventType;
import javax.swing.plaf.basic.BasicArrowButton;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.text.DocumentFilter.FilterBypass;
import org.json.JSONArray;
import org.json.JSONObject;

public class LogsUploadGUI extends JFrame {
   public static JLabel scanningText;
   public static JLabel selectedLoggers;
   ImageIcon loading;
   JLabel gifImg;
   JLayeredPane jLayeredPane;
   JSONObject uploadStatus;
   JLabel mailLabel;
   JLabel mailContentLabel;
   JLabel startDateLabel;
   JLabel endDateLabel;
   JLabel filterLabel;
   JLabel ticketIDLabel;
   JTextField ticketIDField;
   JLabel selectLogLabel;
   JLabel dateRangesLabel;
   JTextField mailTextField;
   JTextArea mailContentTextArea;
   JScrollPane mailContentTextAreaScroll;
   DatePicker datePicker1;
   DatePicker datePicker2;
   DatePickerSettings datePickerSettings1;
   DatePickerSettings datePickerSettings2;
   JComboBox dateRangesComboBox;
   JScrollPane scrollPane;
   JButton uploadButton;
   JListCheckBox jListCheckBox;
   JScrollPane notes;
   BasicArrowButton arrowForLoggers;
   ImageIcon logo;
   String defaultFieldValue = "--select logs--";
   Font headingFont = new Font("Dialog", 1, 12);
   Font fieldFont = new Font("Dialog", 0, 12);
   static final int CUSTOM_RANGE_DATE = 7;

   public LogsUploadGUI() {
      this.init();
      this.setUpProperties();
      this.setListeners();
   }

   private void setUpProperties() {
      this.mailLabel.setBounds(50, 50, 100, 30);
      this.mailLabel.setFont(this.headingFont);
      this.jLayeredPane.add(this.mailLabel);
      this.mailTextField.setFont(this.fieldFont);
      this.mailTextField.setBounds(150, 50, 350, 35);
      this.mailTextField.setBorder(this.setCustomBorder());
      this.mailTextField.setToolTipText("Please enter the mail address");
      this.jLayeredPane.add(this.mailTextField);
      this.mailContentLabel.setBounds(50, 110, 100, 30);
      this.mailContentLabel.setFont(this.headingFont);
      this.jLayeredPane.add(this.mailContentLabel);
      this.mailContentTextArea.setLineWrap(true);
      this.mailContentTextArea.setFont(this.fieldFont);
      this.mailContentTextArea.setBorder(this.setCustomBorder());
      this.mailContentTextArea.setToolTipText("Please describe your issue or query here");
      this.mailContentTextAreaScroll.setBorder(null);
      this.mailContentTextAreaScroll.setBounds(150, 110, 350, 100);
      this.jLayeredPane.add(this.mailContentTextAreaScroll);
      this.ticketIDLabel.setBounds(50, 235, 100, 30);
      this.ticketIDLabel.setFont(this.headingFont);
      this.jLayeredPane.add(this.ticketIDLabel);
      this.ticketIDField.setFont(this.fieldFont);
      this.ticketIDField.setBounds(150, 235, 350, 35);
      this.ticketIDField.setBorder(this.setCustomBorder());
      this.ticketIDField.setToolTipText("If you have ticket ID, enter here");
      this.jLayeredPane.add(this.ticketIDField);
      this.filterLabel.setFont(this.headingFont);
      this.filterLabel.setBounds(50, 310, 150, 30);
      this.jLayeredPane.add(this.filterLabel);
      this.selectLogLabel.setBounds(50, 350, 100, 30);
      this.selectLogLabel.setFont(this.headingFont);
      this.jLayeredPane.add(this.selectLogLabel);
      selectedLoggers.setBounds(150, 350, 200, 30);
      selectedLoggers.setFont(this.headingFont);
      selectedLoggers.setBorder(this.setCustomBorder());
      selectedLoggers.setBackground(Color.WHITE);
      selectedLoggers.setOpaque(true);
      selectedLoggers.setCursor(new Cursor(12));
      selectedLoggers.setText("--select logs--");
      this.jLayeredPane.add(selectedLoggers);
      this.arrowForLoggers.setBounds(350, 350, 30, 30);
      this.arrowForLoggers.setCursor(new Cursor(12));
      this.jLayeredPane.add(this.arrowForLoggers, "South");
      this.scrollPane.setBounds(150, 380, 230, 100);
      this.scrollPane.setFocusable(false);
      this.scrollPane.setFont(this.fieldFont);
      this.scrollPane.setVisible(false);
      this.jLayeredPane.add(this.scrollPane);
      this.dateRangesLabel.setBounds(50, 400, 100, 30);
      this.dateRangesLabel.setFont(this.headingFont);
      this.jLayeredPane.add(this.dateRangesLabel);
      this.dateRangesComboBox.setBounds(150, 400, 230, 30);
      this.dateRangesComboBox.setFocusable(false);
      this.dateRangesComboBox.setSelectedIndex(2);
      this.dateRangesComboBox.setBorder(new LineBorder(Color.LIGHT_GRAY));
      this.dateRangesComboBox.setFont(UIManager.getFont("ComboBox.font"));
      this.dateRangesComboBox.setLightWeightPopupEnabled(true);
      this.dateRangesComboBox.setBackground(Color.WHITE);
      this.dateRangesComboBox.setCursor(new Cursor(12));
      this.dateRangesComboBox.setUI(new BasicComboBoxUI() {
         @Override
         protected JButton createArrowButton() {
            return new BasicArrowButton(5);
         }

         @Override
         protected ComboPopup createPopup() {
            BasicComboPopup basicComboPopup = new BasicComboPopup(this.comboBox);
            basicComboPopup.setBorder(new LineBorder(Color.GRAY));
            return basicComboPopup;
         }
      });
      this.jLayeredPane.add(this.dateRangesComboBox);
      this.startDateLabel.setBounds(50, 450, 100, 30);
      this.startDateLabel.setFont(this.headingFont);
      this.startDateLabel.setVisible(false);
      this.jLayeredPane.add(this.startDateLabel);
      this.datePicker1.setBounds(150, 450, 230, 30);
      this.datePickerSettings1.setFirstDayOfWeek(DayOfWeek.MONDAY);
      this.datePickerSettings1.setSizeDatePanelMinimumHeight(30);
      this.datePickerSettings1.setSizeDatePanelMinimumWidth(30);
      this.datePicker1.setVisible(false);
      this.jLayeredPane.add(this.datePicker1);
      this.endDateLabel.setBounds(50, 500, 100, 30);
      this.endDateLabel.setFont(this.headingFont);
      this.endDateLabel.setVisible(false);
      this.jLayeredPane.add(this.endDateLabel);
      this.datePicker2.setBounds(150, 500, 230, 30);
      this.datePickerSettings2.setFirstDayOfWeek(DayOfWeek.MONDAY);
      this.datePickerSettings2.setSizeDatePanelMinimumHeight(30);
      this.datePickerSettings2.setSizeDatePanelMinimumWidth(30);
      this.datePicker2.setVisible(false);
      this.jLayeredPane.add(this.datePicker2);
      this.uploadButton.setBounds(220, 550, 170, 30);
      this.uploadButton.setCursor(new Cursor(12));
      this.uploadButton.setBorderPainted(false);
      this.uploadButton.setFocusable(false);
      this.jLayeredPane.add(this.uploadButton);
      scanningText.setBounds(220, 590, 80, 30);
      scanningText.setVisible(false);
      this.jLayeredPane.add(scanningText);
      this.gifImg.setBounds(300, 590, 90, 30);
      this.gifImg.setVisible(false);
      this.jLayeredPane.add(this.gifImg);
      this.notes.setBounds(10, 630, 560, 130);
      this.jLayeredPane.add(this.notes);
      this.notes.setBackground(scanningText.getBackground());
   }

   private void init() {
      this.setTitle("LogsUpload Toolkit");
      this.setSize(600, 820);
      this.setLocationRelativeTo(null);
      this.logo = new ImageIcon(String.valueOf(new File(System.getProperty("IMAGE_PATH") + File.separator + "adsspFavicon.jpg")));
      this.setIconImage(this.logo.getImage());
      scanningText = new JLabel();
      this.loading = new ImageIcon(String.valueOf(new File(System.getProperty("IMAGE_PATH") + File.separator + "progressbar.gif")));
      this.gifImg = new JLabel(this.loading, 0);
      this.jLayeredPane = this.getLayeredPane();
      this.uploadStatus = new JSONObject();
      this.mailLabel = new JLabel("*Your Mail");
      this.mailTextField = new JTextField();
      this.ticketIDLabel = new JLabel("Ticket ID");
      this.ticketIDField = new JTextField();
      this.mailContentLabel = new JLabel("Mail Content");
      this.mailContentTextArea = new JTextArea(3, 45);
      this.mailContentTextAreaScroll = new JScrollPane(this.mailContentTextArea, 20, 31);
      this.filterLabel = new JLabel("APPLY FILTERS");
      this.selectLogLabel = new JLabel("*Select Logs");
      selectedLoggers = new JLabel();
      this.jListCheckBox = new JListCheckBox(LogsUploadUtil.loggersListOption, selectedLoggers, this.defaultFieldValue, "All Logs", false);
      this.scrollPane = this.jListCheckBox.getScrollPane();
      this.startDateLabel = new JLabel("Start Date");
      this.datePicker1 = new DatePicker();
      this.datePicker2 = new DatePicker();
      this.datePickerSettings1 = new DatePickerSettings();
      this.datePickerSettings2 = new DatePickerSettings();
      this.endDateLabel = new JLabel("End Date");
      this.dateRangesLabel = new JLabel("Choose Period");
      String[] dateRanges = new String[]{"Today", "Yesterday", "Last 7 Days", "Last 30 Days", "This month", "Last month", "All Dates", "Custom Range"};
      this.dateRangesComboBox = new JComboBox<>(dateRanges);
      JEditorPane editorPane = getjEditorPane();
      this.notes = new JScrollPane(editorPane);
      this.uploadButton = new JButton("Upload");
      this.arrowForLoggers = new BasicArrowButton(5);
   }

   private static JEditorPane getjEditorPane() {
      JEditorPane editorPane = new JEditorPane(
         "text/html",
         "<html><body><ul><strong>Note:</strong><li>Your files will be uploaded to the Bonitas customer file upload tool. Your data will be kept confidential and used only for debugging purposes.  <a href="
            + BonitasUpload.readMeUrl
            + ">Learn more</a></li><li>If High Availability or Load Balancing is enabled for ADSelfService Plus, the log files on each server or node should be uploaded separately.</li></ul></body></html>"
      );
      editorPane.setEditable(false);
      editorPane.setBackground(scanningText.getBackground());
      editorPane.addHyperlinkListener(e -> {
         if (e.getEventType().equals(EventType.ACTIVATED) && Desktop.isDesktopSupported()) {
            Desktop desktop = Desktop.getDesktop();

            try {
               desktop.browse(e.getURL().toURI());
            } catch (Exception var3) {
               var3.printStackTrace();
            }
         }
      });
      return editorPane;
   }

   private void setListeners() {
      this.dateRangesComboBox.addItemListener(e -> {
         this.setDatePickerVisible(Objects.equals(this.dateRangesComboBox.getSelectedItem(), "Custom Range"));
      });
      this.uploadButton.addActionListener(paramActionEvent -> {
         this.scrollPane.setVisible(false);
         JSONObject inputJsonObject = this.validateGivenData();
         if (inputJsonObject != null) {
            int isConsentAccepted = this.askingConsent();
            if (isConsentAccepted != -1) {
               scanningText.setText("initializing");
               scanningText.setVisible(true);
               this.gifImg.setVisible(true);
               this.enableUploadButton(false);
               inputJsonObject.put("USER_CONSENT", isConsentAccepted == 0);
               this.callUploadHandler(inputJsonObject);
            }
         }
      });
      ((AbstractDocument)this.ticketIDField.getDocument()).setDocumentFilter(new DocumentFilter() {
         @Override
         public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs) throws BadLocationException {
            Matcher matcher = Pattern.compile("\\d*").matcher(text);
            if (matcher.matches()) {
               int currentLength = fb.getDocument().getLength();
               int overLimit = currentLength + text.length() - 19 - length;
               if (overLimit > 0) {
                  text = text.substring(0, text.length() - overLimit);
               }

               if (!text.isEmpty()) {
                  super.replace(fb, offset, length, text, attrs);
               }
            }
         }
      });
      selectedLoggers.addMouseListener(new MouseAdapter() {
         @Override
         public void mouseClicked(MouseEvent mouseEvent) {
            if (LogsUploadGUI.this.scrollPane.isEnabled()) {
               LogsUploadGUI.this.scrollPane.setVisible(!LogsUploadGUI.this.scrollPane.isVisible());
            }
         }
      });
      this.arrowForLoggers.addMouseListener(new MouseAdapter() {
         @Override
         public void mouseClicked(MouseEvent mouseEvent) {
            if (LogsUploadGUI.this.scrollPane.isEnabled()) {
               LogsUploadGUI.this.scrollPane.setVisible(!LogsUploadGUI.this.scrollPane.isVisible());
            }
         }
      });
      this.jLayeredPane.addMouseListener(new MouseAdapter() {
         @Override
         public void mouseReleased(MouseEvent mouseEvent) {
            LogsUploadGUI.this.scrollPane.setVisible(false);
         }
      });
   }

   private void enableUploadButton(boolean isEnabled) {
      this.mailTextField.setEnabled(isEnabled);
      this.mailContentTextArea.setEnabled(isEnabled);
      this.scrollPane.setEnabled(isEnabled);
      this.arrowForLoggers.setEnabled(isEnabled);
      selectedLoggers.setEnabled(isEnabled);
      this.dateRangesComboBox.setEnabled(isEnabled);
      this.ticketIDField.setEnabled(isEnabled);
      if (this.startDateLabel.isVisible()) {
         this.datePicker1.setEnabled(isEnabled);
         this.datePicker2.setEnabled(isEnabled);
      }

      this.uploadButton.setEnabled(isEnabled);
      this.uploadButton.setBackground(isEnabled ? new JButton().getBackground() : Color.LIGHT_GRAY);
      this.uploadButton.setCursor(new Cursor(isEnabled ? 12 : 3));
   }

   private void setDatePickerVisible(boolean isVisible) {
      this.startDateLabel.setVisible(isVisible);
      this.endDateLabel.setVisible(isVisible);
      this.datePicker1.setVisible(isVisible);
      this.datePicker2.setVisible(isVisible);
   }

   private void callUploadHandler(final JSONObject inputJsonObject) {
      (new SwingWorker<Void, String>() {
            protected Void doInBackground() {
               LogsUploadGUI.this.uploadStatus = LogsUploadHandler.compressAndUploadLogs(inputJsonObject, false);
               return null;
            }

            @Override
            protected void done() {
               LogsUploadGUI.scanningText.setVisible(false);
               LogsUploadGUI.this.gifImg.setVisible(false);
               boolean noLogsFound = false;
               JEditorPane optionPaneMsg = null;
               if (LogsUploadGUI.this.uploadStatus.has("eSTATUS")) {
                  if (LogsUploadGUI.this.uploadStatus.getString("eSTATUS").contains("zip_gen_failed")) {
                     optionPaneMsg = new JEditorPane("text/html", "<hml><body>An expected error occurred while collecting log files</body></html>");
                  } else if (LogsUploadGUI.this.uploadStatus.getString("eSTATUS").contains("could_not_upload")) {
                     optionPaneMsg = new JEditorPane(
                        "text/html",
                        "<html><body><h2 style=\"color:red\">An unexpected error occurred while uploading your logs</h2>1.You can find the compressed log file at &lt;INSTALLATION_DIRECTORY&gt;/logs/archive/"
                           + LogsUploadGUI.this.uploadStatus.get("fileName")
                           + "<br/>2.Please click <a href=\"https://bonitas.zohocorp.com/#to=support@adselfserviceplus.com\">here</a> to upload the file manually to Bonitas.</body></html>"
                     );
                     optionPaneMsg.addHyperlinkListener(e -> {
                        if (e.getEventType().equals(EventType.ACTIVATED) && Desktop.isDesktopSupported()) {
                           Desktop desktop = Desktop.getDesktop();

                           try {
                              desktop.browse(e.getURL().toURI());
                           } catch (Exception var3) {
                              var3.printStackTrace();
                           }
                        }
                     });
                  } else if (LogsUploadGUI.this.uploadStatus.getString("eSTATUS").contains("no_log_found")) {
                     optionPaneMsg = new JEditorPane(
                        "text/html", "<html><body>No log(s) found for the selected criteria. Please recheck the specifications and try again.</body></html>"
                     );
                     noLogsFound = true;
                  } else {
                     optionPaneMsg = new JEditorPane(
                        "text/html", "<html><body>Failed in " + LogsUploadGUI.this.uploadStatus.getString("eSTATUS") + "</body></html>"
                     );
                  }

                  LogsUploadGUI.this.uploadStatus.remove("eSTATUS");
               } else if (LogsUploadGUI.this.uploadStatus.has("sSTATUS")) {
                  if (LogsUploadGUI.this.uploadStatus.get("sSTATUS").toString().contains("upload_log_success")) {
                     optionPaneMsg = new JEditorPane(
                        "text/html",
                        "<html><body><h2 style=\"color:green\">Uploaded successfully.</h2>Your logs have been uploaded to the Bonitas customer file upload tool.</body></html>"
                     );
                  }

                  LogsUploadGUI.this.uploadStatus.remove("sSTATUS");
               } else {
                  optionPaneMsg = new JEditorPane("text/html", "<html><body>An unexpected error occurred. Please try again later</body></html>");
               }

               if (optionPaneMsg != null) {
                  optionPaneMsg.setEditable(false);
                  optionPaneMsg.setBackground(LogsUploadGUI.scanningText.getBackground());
               }

               JOptionPane.showMessageDialog(LogsUploadGUI.this.jLayeredPane, optionPaneMsg);
               if (noLogsFound) {
                  LogsUploadGUI.this.enableUploadButton(true);
               } else {
                  LogsUploadGUI.this.dispose();
               }
            }

            // $VF: synthetic method
            // $VF: bridge method
            @Override
            protected Object doInBackground() throws Exception {
               return this.doInBackground();
            }
         })
         .execute();
   }

   private JSONObject validateGivenData() {
      if (!StrUtil.isValidEmailID(this.mailTextField.getText())) {
         this.showInvalidMessage("Please enter the valid email address");
         return null;
      } else {
         String dates = this.getDatesLongValue();
         if (dates == null) {
            this.showInvalidMessage("Please enter the valid date");
            return null;
         } else {
            long startDateLong = Long.parseLong(dates.split(" ")[0]);
            long endDateLong = Long.parseLong(dates.split(" ")[1]);
            if (!this.checkTheGivenDateIsValid(startDateLong, endDateLong)) {
               this.showInvalidMessage("Please enter the valid date");
               return null;
            } else {
               JSONArray loggersList = this.jListCheckBox.getSelectedLogs();
               if (loggersList.isEmpty()) {
                  this.showInvalidMessage("Please select the required log files and initiate the upload.");
                  return null;
               } else {
                  JSONObject inputJson = new JSONObject();
                  inputJson.put("FROM_ADDRESS", this.mailTextField.getText());
                  inputJson.put(
                     "MAIL_CONTENT",
                     this.mailContentTextArea.getText() != null && !this.mailContentTextArea.getText().isEmpty() ? this.mailContentTextArea.getText() : ""
                  );
                  inputJson.put("START_TIME", startDateLong);
                  inputJson.put("END_TIME", endDateLong);
                  inputJson.put("SELECTED_LOGGERS", loggersList);
                  String ticketID = this.ticketIDField.getText();
                  if (!ticketID.isEmpty()) {
                     inputJson.put("TICKET_ID", ticketID);
                  }

                  return inputJson;
               }
            }
         }
      }
   }

   private int askingConsent() {
      String message = "Allow ADSelfService Plus to gather product usage information? The data will include details such as the number of objects. It will only be used for statistical and analytical purposes.";
      return JOptionPane.showConfirmDialog(null, message, "Confirmation", 0, 3);
   }

   private String getDatesLongValue() {
      int dateRangeIndex = this.dateRangesComboBox.getSelectedIndex();
      String dates;
      if (dateRangeIndex != 7) {
         dates = LogsUploadUtil.getStartAndEndTime(this.dateRangesComboBox.getSelectedIndex());
      } else {
         dates = (this.datePicker1.getDate() != null ? TimeZoneUtil.getTime(this.datePicker1.getDate().toString()) : "0L")
            + " "
            + (this.datePicker2.getDate() != null ? TimeZoneUtil.getTime(this.datePicker2.getDate().toString()) : "0L");
         if (dates.contains("0L")) {
            dates = null;
         }
      }

      return dates;
   }

   private Border setCustomBorder() {
      Border rounded = new LineBorder(new Color(210, 210, 210), 2, true);
      Border empty = new EmptyBorder(5, 5, 0, 0);
      return new CompoundBorder(rounded, empty);
   }

   private void showInvalidMessage(String errorMessage) {
      JOptionPane.showMessageDialog(this.jLayeredPane, errorMessage);
   }

   private boolean checkTheGivenDateIsValid(long date1, long date2) {
      long currLong = Calendar.getInstance().getTime().getTime();
      return date1 >= 0L && date2 >= 0L && currLong >= date1 && currLong >= date2 ? date1 <= date2 : false;
   }

   public static void main(String[] paramArrayOfString) {
      EventQueue.invokeLater(() -> {
         LogsUploadGUI logsUploadGUI = new LogsUploadGUI();
         logsUploadGUI.setVisible(true);
         logsUploadGUI.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent param1WindowEvent) {
               System.exit(0);
            }
         });
      });
   }
}
