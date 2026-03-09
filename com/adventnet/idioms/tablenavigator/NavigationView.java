package com.adventnet.idioms.tablenavigator;

import com.adventnet.beans.rangenavigator.ActionComboPanel;
import com.adventnet.beans.rangenavigator.LabeledNumericTextField;
import com.adventnet.beans.rangenavigator.NavigationButtonsPanel;
import com.adventnet.beans.rangenavigator.PageLengthPanel;
import com.adventnet.beans.rangenavigator.RangeNavigator;
import com.adventnet.beans.rangenavigator.RangePanel;
import com.adventnet.beans.rangenavigator.events.ActionComboListener;
import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

public class NavigationView extends JPanel {
   private Component viewRangeComp;
   private JPanel customComponentPanel;
   private JPanel jPanel1;
   private JScrollPane jsp;
   protected RangeNavigator rangeNavigator;

   public NavigationView() {
      this.initComponents();
      this.init();
   }

   private void init() {
      this.setCustomComponentsPanelVisible(false);
   }

   public Component add(Component var1) {
      return this.addViewRangeComponent(var1);
   }

   public void setCustomComponentsPanelVisible(boolean var1) {
      GridBagLayout var2 = (GridBagLayout)this.jPanel1.getLayout();
      GridBagConstraints var3 = var2.getConstraints(this.getRangeNavigator());
      GridBagConstraints var4 = var2.getConstraints(this.getCustomComponentsPanel());
      if (var1) {
         var3.weightx = 0.0;
         var4.weightx = 0.1;
      } else {
         var3.weightx = 0.1;
         var4.weightx = 0.0;
      }

      var2.setConstraints(this.getRangeNavigator(), var3);
      var2.setConstraints(this.getCustomComponentsPanel(), var4);
      this.customComponentPanel.setVisible(var1);
   }

   public JPanel getCustomComponentsPanel() {
      return this.customComponentPanel;
   }

   private Component addViewRangeComponent(Component var1) {
      if (this.viewRangeComp != null) {
         this.remove(this.viewRangeComp);
      }

      this.viewRangeComp = var1;
      this.jsp.getViewport().add(var1);
      return var1;
   }

   public RangeNavigator getRangeNavigator() {
      return this.rangeNavigator;
   }

   public void addActionComboListener(ActionComboListener var1) {
      this.rangeNavigator.addActionComboListener(var1);
   }

   public void removeActionComboListener(ActionComboListener var1) {
      this.rangeNavigator.removeActionComboListener(var1);
   }

   public LabeledNumericTextField getTotalPanel() {
      return this.rangeNavigator.getTotalPanel();
   }

   public RangePanel getFromToPanel() {
      return this.rangeNavigator.getFromToPanel();
   }

   public RangePanel getPagePanel() {
      return this.rangeNavigator.getPagePanel();
   }

   public PageLengthPanel getPageLengthPanel() {
      return this.rangeNavigator.getPageLengthPanel();
   }

   public NavigationButtonsPanel getButtonPanel() {
      return this.rangeNavigator.getButtonPanel();
   }

   public ActionComboPanel getActionPanel() {
      return this.rangeNavigator.getActionPanel();
   }

   public long getCurrentPage() {
      return this.rangeNavigator.getCurrentPage();
   }

   public long getTotalPages() {
      return this.rangeNavigator.getTotalPages();
   }

   public void setPageLengths(long[] var1) {
      this.rangeNavigator.setPageLengths(var1);
   }

   public long[] getPageLengths() {
      return this.rangeNavigator.getPageLengths();
   }

   public long getPageLength() {
      return this.rangeNavigator.getPageLength();
   }

   public void setTotalLabel(String var1) {
      this.rangeNavigator.setTotalLabel(var1);
   }

   public void setFromLabel(String var1) {
      this.rangeNavigator.setFromLabel(var1);
   }

   public void setToLabel(String var1) {
      this.rangeNavigator.setToLabel(var1);
   }

   public void setPageLabel(String var1) {
      this.rangeNavigator.setPageLabel(var1);
   }

   public void setShowLabel(String var1) {
      this.rangeNavigator.setShowLabel(var1);
   }

   public JLabel getTotalLabel() {
      return this.rangeNavigator.getTotalLabel();
   }

   public JLabel getFromLabel() {
      return this.rangeNavigator.getFromLabel();
   }

   public JLabel getToLabel() {
      return this.rangeNavigator.getToLabel();
   }

   public JLabel getPageLabel() {
      return this.rangeNavigator.getPageLabel();
   }

   public JLabel getShowLabel() {
      return this.rangeNavigator.getShowLabel();
   }

   public JScrollPane getScrollPane() {
      return this.jsp;
   }

   private void initComponents() {
      this.jsp = new JScrollPane();
      this.jPanel1 = new JPanel();
      this.rangeNavigator = new RangeNavigator();
      this.customComponentPanel = new JPanel();
      this.setLayout(new GridBagLayout());
      this.jsp.setHorizontalScrollBarPolicy(31);
      this.jsp.setAutoscrolls(true);
      GridBagConstraints var1 = new GridBagConstraints();
      var1.gridx = 0;
      var1.gridy = 1;
      var1.fill = 1;
      var1.anchor = 11;
      var1.weightx = 0.1;
      var1.weighty = 0.1;
      this.add(this.jsp, var1);
      this.jPanel1.setLayout(new GridBagLayout());
      var1 = new GridBagConstraints();
      var1.gridx = 1;
      var1.gridy = 0;
      var1.anchor = 13;
      var1.insets = new Insets(0, 5, 0, 0);
      this.jPanel1.add(this.rangeNavigator, var1);
      var1 = new GridBagConstraints();
      var1.gridx = 0;
      var1.gridy = 0;
      var1.fill = 1;
      var1.anchor = 17;
      var1.weightx = 0.1;
      this.jPanel1.add(this.customComponentPanel, var1);
      var1 = new GridBagConstraints();
      var1.fill = 1;
      var1.anchor = 11;
      this.add(this.jPanel1, var1);
   }
}
