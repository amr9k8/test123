package com.manageengine.adssp.server.support.logsupload.offlinemode;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.ListCellRenderer;
import javax.swing.UIManager;
import org.json.JSONArray;

public class JListCheckBox {
   JList listCheckBox;
   JScrollPane scrollPane;
   JList listDescription;
   JLabel fieldLabel;
   String defaultFieldValue = "--select value--";
   String allSelectionFieldValue = "All selection";
   public static boolean isReqChecked = true;
   Font fieldFont = new Font("DialogInput", 0, 12);
   int length;

   public JListCheckBox(JSONArray loggersList, JLabel fieldValue, String defaultValue, String allSelectionValue, boolean isChecked) {
      this.defaultFieldValue = defaultValue;
      this.fieldLabel = fieldValue;
      this.allSelectionFieldValue = allSelectionValue;
      isReqChecked = isChecked;
      this.init(loggersList);
      this.setProperties();
      this.setListeners();
   }

   public JListCheckBox(JSONArray loggersList) {
      this.init(loggersList);
      this.setProperties();
      this.setListeners();
   }

   public void init(JSONArray loggersList) {
      this.listDescription = new JList<>(this.getValueFromArray(loggersList));
      this.listDescription.setFocusable(false);
      this.length = loggersList.length();
      this.listCheckBox = new JList<>(this.buildCheckBoxes(this.length));
      this.scrollPane = new JScrollPane();
   }

   private void setProperties() {
      this.listCheckBox.setSelectionMode(2);
      this.listCheckBox.setCellRenderer(new JListCheckBox.CheckBoxRenderer());
      this.listCheckBox.setFixedCellWidth(25);
      this.listCheckBox.setFixedCellHeight(25);
      this.listDescription.setFixedCellHeight(25);
      this.listDescription.setFixedCellWidth(60);
      this.listDescription.setFocusable(false);
      this.listDescription.setSelectionBackground(Color.WHITE);
      this.listDescription.setSelectionForeground(Color.BLUE);
      this.listDescription.setOpaque(true);
      this.scrollPane.setRowHeaderView(this.listCheckBox);
      this.scrollPane.setViewportView(this.listDescription);
   }

   private void setListeners() {
      this.listDescription.addMouseListener(new MouseAdapter() {
         @Override
         public void mouseClicked(MouseEvent mouseEvent) {
            JListCheckBox.this.getDescListener(JListCheckBox.this.listDescription.locationToIndex(mouseEvent.getPoint()));
         }
      });
      this.listCheckBox.addMouseListener(new MouseAdapter() {
         @Override
         public void mouseClicked(MouseEvent mouseEvent) {
            JListCheckBox.this.getDescListener(JListCheckBox.this.listCheckBox.locationToIndex(mouseEvent.getPoint()));
         }
      });
   }

   public JSONArray getSelectedLogs() {
      JSONArray jsonArray = new JSONArray();

      for (int i = 0; i < this.listCheckBox.getModel().getSize(); i++) {
         JListCheckBox.CheckBox item = (JListCheckBox.CheckBox)this.listCheckBox.getModel().getElementAt(i);
         if (item.isChecked()) {
            jsonArray.put(i);
         }
      }

      return jsonArray;
   }

   public String getSelectedLogList() {
      StringBuilder stringBuilder = new StringBuilder();

      for (int i = 1; i < this.listCheckBox.getModel().getSize(); i++) {
         JListCheckBox.CheckBox item = (JListCheckBox.CheckBox)this.listCheckBox.getModel().getElementAt(i);
         if (item.isChecked()) {
            stringBuilder.append(this.listDescription.getModel().getElementAt(i));
            stringBuilder.append(", ");
         }
      }

      return stringBuilder.length() <= 0 ? stringBuilder.append(this.defaultFieldValue).toString() : stringBuilder.substring(0, stringBuilder.length() - 2);
   }

   private void getDescListener(int selectedIndex) {
      if (selectedIndex >= 0) {
         if (selectedIndex == 0) {
            JListCheckBox.CheckBox allLog = (JListCheckBox.CheckBox)this.listCheckBox.getModel().getElementAt(0);
            allLog.setChecked(!allLog.isChecked());
            boolean setSelected = allLog.isChecked;
            this.setSelection(setSelected);
         } else {
            JListCheckBox.CheckBox item = (JListCheckBox.CheckBox)this.listCheckBox.getModel().getElementAt(selectedIndex);
            item.setChecked(!item.isChecked());
            int count = this.getCheckedCount();
            this.checkAllLogOption(count == this.length - 1);
         }

         if (this.getCheckedCount() == this.length - 1) {
            this.fieldLabel.setText(this.allSelectionFieldValue);
         } else {
            this.fieldLabel.setText(this.getSelectedLogList());
         }

         this.listCheckBox.repaint();
      }
   }

   public void setSelection(boolean setSelected) {
      for (int i = 1; i < this.listCheckBox.getModel().getSize(); i++) {
         JListCheckBox.CheckBox item = (JListCheckBox.CheckBox)this.listCheckBox.getModel().getElementAt(i);
         item.setChecked(setSelected);
      }
   }

   private void checkAllLogOption(boolean checked) {
      JListCheckBox.CheckBox item = (JListCheckBox.CheckBox)this.listCheckBox.getModel().getElementAt(0);
      if (item.isChecked() != checked) {
         item.setChecked(checked);
      }
   }

   private int getCheckedCount() {
      int count = 0;

      for (int i = 1; i < this.listCheckBox.getModel().getSize(); i++) {
         JListCheckBox.CheckBox item = (JListCheckBox.CheckBox)this.listCheckBox.getModel().getElementAt(i);
         if (item.isChecked()) {
            count++;
         }
      }

      return count;
   }

   public JScrollPane getScrollPane() {
      return this.scrollPane;
   }

   private String[] getValueFromArray(JSONArray jsonArray) {
      String[] array = new String[jsonArray.length()];

      for (int i = 0; i < jsonArray.length(); i++) {
         array[i] = jsonArray.getJSONObject(i).get(String.valueOf(i)).toString();
      }

      return array;
   }

   private JListCheckBox.CheckBox[] buildCheckBoxes(int totalItems) {
      JListCheckBox.CheckBox[] checkBoxes = new JListCheckBox.CheckBox[totalItems];

      for (int counter = 0; counter < totalItems; counter++) {
         checkBoxes[counter] = new JListCheckBox.CheckBox();
      }

      return checkBoxes;
   }

   class CheckBox {
      private boolean isChecked = JListCheckBox.isReqChecked;

      public boolean isChecked() {
         return this.isChecked;
      }

      public void setChecked(boolean var1) {
         this.isChecked = var1;
      }
   }

   class CheckBoxRenderer extends JCheckBox implements ListCellRenderer {
      public CheckBoxRenderer() {
         this.setBackground(UIManager.getColor("List.textBackground"));
         this.setForeground(UIManager.getColor("List.textForeground"));
      }

      @Override
      public Component getListCellRendererComponent(JList listBox, Object obj, int currentindex, boolean isChecked, boolean hasFocus) {
         this.setSelected(((JListCheckBox.CheckBox)obj).isChecked());
         return this;
      }
   }
}
