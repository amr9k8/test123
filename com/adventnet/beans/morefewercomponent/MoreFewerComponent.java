package com.adventnet.beans.morefewercomponent;

import com.adventnet.beans.criteriatable.AttributeModel;
import com.adventnet.beans.criteriatable.AttributeValueEditorComponent;
import com.adventnet.beans.criteriatable.AttributeValueEditorComponentsTable;
import com.adventnet.beans.criteriatable.ComparatorsTable;
import com.adventnet.beans.criteriatable.Criteria;
import com.adventnet.beans.criteriatable.CriteriaTable;
import com.adventnet.beans.criteriatable.Criterion;
import com.adventnet.beans.criteriatable.events.AttributeModelEvent;
import com.adventnet.beans.criteriatable.events.AttributeModelListener;
import com.adventnet.beans.criteriatable.events.CriteriaChangeEvent;
import com.adventnet.beans.criteriatable.events.CriteriaChangeListener;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.util.HashMap;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.DefaultTableModel;

public class MoreFewerComponent extends JPanel implements ListSelectionListener, CriteriaChangeListener, AttributeModelListener {
   public static final int MATCH_ALL = 0;
   public static final int MATCH_ANY = 1;
   private int defaultOption = 1;
   private boolean advancedMode;
   private ResourceBundle bundle;
   private int maximumCriterionLimit = -1;
   private int minimumCriterionLimit = 1;
   private String operatorForMatchAnyOption;
   private String operatorForMatchAllOption;
   private HashMap stateMap;
   private JCheckBox advancedOption;
   private JPanel buttonPanel;
   private JButton clear;
   private JScrollPane criteriaPane;
   private CriteriaTable criteriaTable1;
   private JButton fewer;
   private JPanel jPanel1;
   private JPanel jPanel2;
   private JSeparator jSeparator1;
   private JRadioButton matchAll;
   private JRadioButton matchAny;
   private ButtonGroup matchOptions;
   private JPanel matchOptionsPanel;
   private JButton more;
   private JButton moveDown;
   private JButton moveUp;
   private JPanel optionsPanel;
   private JButton[] buttons;
   private JRadioButton[] radButtons;

   public MoreFewerComponent() {
      this(1);
   }

   public MoreFewerComponent(int var1) {
      this.minimumCriterionLimit = var1;
      this.initComponents();
      this.init();
   }

   private void init() {
      this.stateMap = new HashMap();
      this.buttons = new JButton[]{this.moveDown, this.moveUp, this.clear, this.fewer, this.more};
      this.radButtons = new JRadioButton[]{this.matchAll, this.matchAny};
      this.setAdvancedMode(false);
      this.criteriaTable1.setTableHeader(null);
      this.criteriaTable1.setSelectionBackground(this.criteriaTable1.getBackground());
      this.criteriaPane.getViewport().setBackground(this.criteriaTable1.getBackground());
      this.setButtonsInitialState();
      this.addListeners();
      if (this.getAttributeModel().getOperatorsCount() > 1) {
         this.setOperatorForMatchAllOption(this.getAttributeModel().getOperator(0));
         this.setOperatorForMatchAnyOption(this.getAttributeModel().getOperator(1));
      }

      this.selectDefaultMatchOption();
      this.setResourceBundle(ResourceBundle.getBundle("com/adventnet/beans/morefewercomponent/morefewercomponent"));
   }

   public void setDefaultMatchOption(int var1) {
      this.defaultOption = var1;
      this.selectDefaultMatchOption();
   }

   public int getDefaultMatchOption() {
      return this.defaultOption;
   }

   private void selectDefaultMatchOption() {
      if (this.defaultOption == 1) {
         this.matchAny.doClick();
      } else if (this.defaultOption == 0) {
         this.matchAll.doClick();
      }
   }

   public void setEnabled(boolean var1) {
      if (this.isEnabled() != var1) {
         super.setEnabled(var1);
         this.criteriaTable1.cancelEditing();
         this.criteriaTable1.setEnabled(var1);
         this.criteriaTable1.setFocusable(var1);
         if (!var1) {
            this.saveState();

            for (int var2 = 0; var2 < this.buttons.length; var2++) {
               this.buttons[var2].setEnabled(false);
            }

            for (int var3 = 0; var3 < this.radButtons.length; var3++) {
               this.radButtons[var3].setEnabled(false);
            }

            this.advancedOption.setEnabled(false);
         } else {
            this.revertState();
         }
      }
   }

   private void saveState() {
      for (int var1 = 0; var1 < this.buttons.length; var1++) {
         this.stateMap.put(this.buttons[var1], new Boolean(this.buttons[var1].isEnabled()));
      }

      for (int var2 = 0; var2 < this.radButtons.length; var2++) {
         this.stateMap.put(this.radButtons[var2], new Boolean(this.radButtons[var2].isEnabled()));
      }

      this.stateMap.put(this.advancedOption, new Boolean(this.advancedOption.isEnabled()));
   }

   private void revertState() {
      for (int var1 = 0; var1 < this.buttons.length; var1++) {
         this.buttons[var1].setEnabled(this.getState(this.buttons[var1]));
      }

      for (int var2 = 0; var2 < this.radButtons.length; var2++) {
         this.radButtons[var2].setEnabled(this.getState(this.radButtons[var2]));
      }

      this.advancedOption.setEnabled(this.getState(this.advancedOption));
   }

   private boolean getState(Object var1) {
      Boolean var2 = (Boolean)this.stateMap.get(var1);
      return var2 == null ? ((JComponent)var1).isEnabled() : var2;
   }

   private void setUpTexts() {
      this.matchAll.setText(this.getString("Match All"));
      this.matchAny.setText(this.getString("Match Any"));
      this.advancedOption.setText(this.getString("Advanced"));
      this.more.setToolTipText(this.getString("More"));
      this.fewer.setToolTipText(this.getString("Fewer"));
      this.clear.setToolTipText(this.getString("Clear"));
      this.moveUp.setToolTipText(this.getString("Move Up"));
      this.moveDown.setToolTipText(this.getString("Move Down"));
   }

   private void addListeners() {
      this.criteriaTable1.getSelectionModel().addListSelectionListener(this);
      this.criteriaTable1.addCriteriaChangeListener(this);
      this.getAttributeModel().addAttributeModelListener(this);
      this.setEnabled(this.getAttributeModel().getAttributeCount() > 0);
   }

   public void setAttributeModel(AttributeModel var1) {
      AttributeModel var2 = this.criteriaTable1.getAttributeModel();
      if (var2 != var1) {
         this.criteriaTable1.setAttributeModel(var1);
         this.clearAllCriterions();
         this.getAttributeModel().addAttributeModelListener(this);
         this.setEnabled(this.getAttributeModel().getAttributeCount() > 0);
      }
   }

   public AttributeModel getAttributeModel() {
      return this.criteriaTable1.getAttributeModel();
   }

   public int getMinimumCriterionLimit() {
      return this.getCriteriaTable().getMinimumCriterionLimit();
   }

   public void setMaximumCriterionLimit(int var1) {
      if (var1 > 0 && var1 >= this.getCriteriaTable().getCriterionCount() && var1 > this.getMinimumCriterionLimit()) {
         this.maximumCriterionLimit = var1;
      }
   }

   public int getMaximumCriterionLimit() {
      return this.maximumCriterionLimit;
   }

   public CriteriaTable getCriteriaTable() {
      return this.criteriaTable1;
   }

   public void setAdvancedMode(boolean var1) {
      this.advancedMode = var1;
      this.setMode();
   }

   public boolean isAdvancedMode() {
      return this.advancedMode;
   }

   private void setMode() {
      if (this.isAdvancedMode()) {
         this.enableDisbleMoveButtons();
      } else {
         this.moveUp.setEnabled(false);
         this.moveDown.setEnabled(false);
      }

      this.matchAll.setEnabled(!this.isAdvancedMode());
      this.matchAny.setEnabled(!this.isAdvancedMode());
      this.advancedOption.setSelected(this.isAdvancedMode());
      this.criteriaTable1.setAdvancedMode(this.isAdvancedMode());
   }

   private void initComponents() {
      this.matchOptions = new ButtonGroup();
      this.optionsPanel = new JPanel();
      this.jPanel2 = new JPanel();
      this.advancedOption = new JCheckBox();
      this.matchOptionsPanel = new JPanel();
      this.matchAny = new JRadioButton();
      this.matchAll = new JRadioButton();
      this.jPanel1 = new JPanel();
      this.criteriaPane = new JScrollPane();
      this.criteriaTable1 = new CriteriaTable(this.minimumCriterionLimit);
      this.buttonPanel = new JPanel();
      this.moveUp = new JButton();
      this.moveDown = new JButton();
      this.fewer = new JButton();
      this.more = new JButton();
      this.clear = new JButton();
      this.jSeparator1 = new JSeparator();
      this.setLayout(new BorderLayout(0, 5));
      this.setMaximumSize(new Dimension(300, 200));
      this.optionsPanel.setLayout(new BorderLayout());
      this.jPanel2.setLayout(new GridBagLayout());
      this.advancedOption.setFont(new Font("Dialog", 0, 12));
      this.advancedOption.setMnemonic('d');
      this.advancedOption.addActionListener(new MoreFewerComponent$1(this));
      GridBagConstraints var1 = new GridBagConstraints();
      var1.insets = new Insets(0, 3, 0, 0);
      var1.anchor = 17;
      var1.weightx = 0.1;
      this.jPanel2.add(this.advancedOption, var1);
      this.matchOptionsPanel.setLayout(new GridBagLayout());
      this.matchAny.setFont(new Font("Dialog", 0, 12));
      this.matchAny.setMnemonic('n');
      this.matchAny.setSelected(true);
      this.matchOptions.add(this.matchAny);
      this.matchAny.addActionListener(new MoreFewerComponent$2(this));
      var1 = new GridBagConstraints();
      var1.gridx = 0;
      var1.gridy = 0;
      this.matchOptionsPanel.add(this.matchAny, var1);
      this.matchAll.setFont(new Font("Dialog", 0, 12));
      this.matchAll.setMnemonic('a');
      this.matchOptions.add(this.matchAll);
      this.matchAll.addActionListener(new MoreFewerComponent$3(this));
      var1 = new GridBagConstraints();
      var1.gridx = 1;
      var1.gridy = 0;
      var1.insets = new Insets(0, 10, 0, 0);
      this.matchOptionsPanel.add(this.matchAll, var1);
      var1 = new GridBagConstraints();
      var1.insets = new Insets(0, 0, 0, 3);
      var1.anchor = 13;
      var1.weightx = 0.1;
      this.jPanel2.add(this.matchOptionsPanel, var1);
      this.optionsPanel.add(this.jPanel2, "Center");
      this.add(this.optionsPanel, "North");
      this.jPanel1.setLayout(new BorderLayout());
      this.criteriaPane.setViewportView(this.criteriaTable1);
      this.jPanel1.add(this.criteriaPane, "Center");
      this.buttonPanel.setLayout(new GridBagLayout());
      this.moveUp.setFont(new Font("Dialog", 0, 12));
      this.moveUp.setIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/morefewercomponent/up.gif")));
      this.moveUp.setMnemonic('u');
      this.moveUp.setToolTipText("Move Up");
      this.moveUp.setMinimumSize(new Dimension(20, 20));
      this.moveUp.setPreferredSize(new Dimension(20, 20));
      this.moveUp.addActionListener(new MoreFewerComponent$4(this));
      var1 = new GridBagConstraints();
      var1.gridx = 3;
      var1.gridy = 1;
      var1.insets = new Insets(3, 5, 2, 0);
      var1.anchor = 13;
      var1.weightx = 0.1;
      this.buttonPanel.add(this.moveUp, var1);
      this.moveDown.setFont(new Font("Dialog", 0, 12));
      this.moveDown.setIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/morefewercomponent/down.gif")));
      this.moveDown.setMnemonic('w');
      this.moveDown.setToolTipText("Move Down");
      this.moveDown.setMinimumSize(new Dimension(20, 20));
      this.moveDown.setPreferredSize(new Dimension(20, 20));
      this.moveDown.addActionListener(new MoreFewerComponent$5(this));
      var1 = new GridBagConstraints();
      var1.gridx = 4;
      var1.gridy = 1;
      var1.insets = new Insets(3, 5, 2, 5);
      var1.anchor = 13;
      this.buttonPanel.add(this.moveDown, var1);
      this.fewer.setFont(new Font("Dialog", 0, 12));
      this.fewer.setIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/morefewercomponent/fewer.gif")));
      this.fewer.setMnemonic('f');
      this.fewer.setToolTipText("Fewer");
      this.fewer.setMinimumSize(new Dimension(20, 20));
      this.fewer.setPreferredSize(new Dimension(20, 20));
      this.fewer.addActionListener(new MoreFewerComponent$6(this));
      var1 = new GridBagConstraints();
      var1.gridx = 1;
      var1.gridy = 1;
      var1.insets = new Insets(3, 0, 2, 5);
      var1.anchor = 17;
      this.buttonPanel.add(this.fewer, var1);
      this.more.setFont(new Font("Dialog", 0, 12));
      this.more.setIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/morefewercomponent/more.gif")));
      this.more.setMnemonic('m');
      this.more.setToolTipText("More");
      this.more.setMinimumSize(new Dimension(20, 20));
      this.more.setPreferredSize(new Dimension(20, 20));
      this.more.addActionListener(new MoreFewerComponent$7(this));
      var1 = new GridBagConstraints();
      var1.gridx = 0;
      var1.gridy = 1;
      var1.insets = new Insets(3, 5, 2, 5);
      var1.anchor = 17;
      this.buttonPanel.add(this.more, var1);
      this.clear.setFont(new Font("Dialog", 0, 12));
      this.clear.setIcon(new ImageIcon(this.getClass().getResource("/com/adventnet/beans/morefewercomponent/clear.gif")));
      this.clear.setMnemonic('c');
      this.clear.setToolTipText("Clear");
      this.clear.setMinimumSize(new Dimension(20, 20));
      this.clear.setPreferredSize(new Dimension(20, 20));
      this.clear.addActionListener(new MoreFewerComponent$8(this));
      var1 = new GridBagConstraints();
      var1.gridx = 2;
      var1.gridy = 1;
      var1.insets = new Insets(3, 10, 2, 5);
      var1.anchor = 17;
      var1.weightx = 0.1;
      this.buttonPanel.add(this.clear, var1);
      var1 = new GridBagConstraints();
      var1.gridwidth = 0;
      var1.fill = 2;
      var1.insets = new Insets(0, 3, 0, 3);
      this.buttonPanel.add(this.jSeparator1, var1);
      this.jPanel1.add(this.buttonPanel, "North");
      this.add(this.jPanel1, "Center");
   }

   private void matchAllActionPerformed(ActionEvent var1) {
      this.criteriaTable1.useOperatorForAllCriterions(this.getOperatorForMatchAllOption());
   }

   private void matchAnyActionPerformed(ActionEvent var1) {
      this.criteriaTable1.useOperatorForAllCriterions(this.getOperatorForMatchAnyOption());
   }

   private void moveDownActionPerformed(ActionEvent var1) {
      int var2 = this.criteriaTable1.getSelectedRows()[0];
      int var3 = this.criteriaTable1.getSelectedRows()[this.criteriaTable1.getSelectedRowCount() - 1];
      this.criteriaTable1.moveCriterionDown(var2, var3);
   }

   private void moveUpActionPerformed(ActionEvent var1) {
      int var2 = this.criteriaTable1.getSelectedRows()[0];
      int var3 = this.criteriaTable1.getSelectedRows()[this.criteriaTable1.getSelectedRowCount() - 1];
      this.criteriaTable1.moveCriterionUp(var2, var3);
   }

   private void advancedOptionActionPerformed(ActionEvent var1) {
      this.getCriteriaTable().setAdvancedMode(this.advancedOption.isSelected());
      this.setAdvancedMode(this.advancedOption.isSelected());
      this.valueChanged(null);
   }

   private void setButtonsInitialState() {
      this.moveUp.setEnabled(false);
      this.moveDown.setEnabled(false);
      if (this.criteriaTable1.getCriterionCount() <= this.getMinimumCriterionLimit()) {
         this.clear.setEnabled(false);
         this.fewer.setEnabled(false);
      } else {
         this.clear.setEnabled(true);
         this.fewer.setEnabled(true);
      }
   }

   private void clearActionPerformed(ActionEvent var1) {
      this.criteriaTable1.clearAllCriterions();
   }

   private void fewerActionPerformed(ActionEvent var1) {
      this.criteriaTable1.removeLastCriterion();
   }

   private void moreActionPerformed(ActionEvent var1) {
      this.criteriaTable1.addNewCriterion();
   }

   private void enableDisbleMoveButtons() {
      if (this.criteriaTable1.getSelectedRowCount() > 0 && this.criteriaTable1.getSelectedRow() != -1) {
         int var1 = this.criteriaTable1.getSelectedRows()[0];
         int var2 = this.criteriaTable1.getSelectedRows()[this.criteriaTable1.getSelectedRowCount() - 1];
         if (this.criteriaTable1.isValidToGroup(var1, var2)) {
            if (var1 - 1 >= 0) {
               if (this.isAdvancedMode()) {
                  this.moveUp.setEnabled(true);
               }
            } else {
               this.moveUp.setEnabled(false);
            }

            if (var2 + 1 < this.criteriaTable1.getRowCount()) {
               if (this.isAdvancedMode()) {
                  this.moveDown.setEnabled(true);
               }
            } else {
               this.moveDown.setEnabled(false);
            }
         } else {
            this.moveUp.setEnabled(false);
            this.moveDown.setEnabled(false);
         }
      } else {
         this.moveUp.setEnabled(false);
         this.moveDown.setEnabled(false);
      }
   }

   public void valueChanged(ListSelectionEvent var1) {
      if (this.isAdvancedMode()) {
         this.enableDisbleMoveButtons();
      }
   }

   public void criteriaChanged(CriteriaChangeEvent var1) {
      if (this.criteriaTable1.getCriterionCount() <= this.getMinimumCriterionLimit()) {
         this.clear.setEnabled(false);
         this.fewer.setEnabled(false);
      } else {
         this.clear.setEnabled(true);
         this.fewer.setEnabled(true);
      }

      if (this.maximumCriterionLimit > 0 && this.criteriaTable1.getCriterionCount() >= this.maximumCriterionLimit) {
         this.more.setEnabled(false);
      } else {
         this.more.setEnabled(true);
      }

      this.enableDisbleMoveButtons();
   }

   public void setButtonsPanelVisible(boolean var1) {
      this.buttonPanel.setVisible(var1);
   }

   public boolean isButtonsPanelVisible() {
      return this.buttonPanel.isVisible();
   }

   public void setMoreButtonVisible(boolean var1) {
      this.more.setVisible(var1);
   }

   public boolean isMoreButtonVisible() {
      return this.more.isVisible();
   }

   public void setFewerButtonVisible(boolean var1) {
      this.fewer.setVisible(var1);
   }

   public boolean isFewerButtonVisible() {
      return this.fewer.isVisible();
   }

   public void setClearButtonVisible(boolean var1) {
      this.clear.setVisible(var1);
   }

   public boolean isClearButtonVisible() {
      return this.clear.isVisible();
   }

   public void setMoveUpButtonVisible(boolean var1) {
      this.moveUp.setVisible(var1);
   }

   public boolean isMoveUpButtonVisible() {
      return this.moveUp.isVisible();
   }

   public void setMoveDownButtonVisible(boolean var1) {
      this.moveDown.setVisible(var1);
   }

   public boolean isMoveDownButtonVisible() {
      return this.moveDown.isVisible();
   }

   public void setOptionsPanelVisible(boolean var1) {
      this.optionsPanel.setVisible(var1);
   }

   public boolean isOptionsPanelVisible() {
      return this.optionsPanel.isVisible();
   }

   public void setAdvancedOptionVisible(boolean var1) {
      this.advancedOption.setVisible(var1);
   }

   public boolean isAdvancedOptionVisible() {
      return this.advancedOption.isVisible();
   }

   public void setMatchOptionsVisible(boolean var1) {
      this.matchOptionsPanel.setVisible(var1);
   }

   public boolean isMatchOptionsVisible() {
      return this.matchOptionsPanel.isVisible();
   }

   public void setMoreButtonIcon(Icon var1) {
      this.more.setIcon(var1);
   }

   public Icon getMoreButtonIcon() {
      return this.more.getIcon();
   }

   public void setFewerButtonIcon(Icon var1) {
      this.fewer.setIcon(var1);
   }

   public Icon getFewerButtonIcon() {
      return this.fewer.getIcon();
   }

   public void setClearButtonIcon(Icon var1) {
      this.clear.setIcon(var1);
   }

   public Icon getClearButtonIcon() {
      return this.clear.getIcon();
   }

   public void setMoveUpButtonIcon(Icon var1) {
      this.moveUp.setIcon(var1);
   }

   public Icon getMoveUpButtonIcon() {
      return this.moveUp.getIcon();
   }

   public void setMoveDownButtonIcon(Icon var1) {
      this.moveDown.setIcon(var1);
   }

   public Icon getMoveDownButtonIcon() {
      return this.moveDown.getIcon();
   }

   public void setAdvancedOptionText(String var1) {
      this.advancedOption.setText(var1);
   }

   public String getAdvancedOptionText() {
      return this.advancedOption.getText();
   }

   public void setMatchAllOptionText(String var1) {
      this.matchAll.setText(var1);
   }

   public String getMatchAllOptionText() {
      return this.matchAll.getText();
   }

   public void setMatchAnyOptionText(String var1) {
      this.matchAny.setText(var1);
   }

   public String getMatchAnyOptionText() {
      return this.matchAny.getText();
   }

   public void setOperatorForMatchAnyOption(String var1) {
      this.operatorForMatchAnyOption = var1;
   }

   public String getOperatorForMatchAnyOption() {
      return this.operatorForMatchAnyOption;
   }

   public void setOperatorForMatchAllOption(String var1) {
      this.operatorForMatchAllOption = var1;
   }

   public String getOperatorForMatchAllOption() {
      return this.operatorForMatchAllOption;
   }

   public Criteria getInputCriteria() {
      return this.criteriaTable1.getCriteria();
   }

   public void addOperandToDisplay(String var1) {
      this.getCriteriaTable().addOperandToDisplay(var1);
      this.changeMode();
      this.changeMatchOption();
   }

   public void addCriteriaToDisplay(Criteria var1) {
      this.getCriteriaTable().addCriteriaToDisplay(var1);
      this.changeMode();
      this.changeMatchOption();
   }

   public void addCriterionToDisplay(Criterion var1) {
      this.getCriteriaTable().addCriterionToDisplay(var1);
      this.changeMode();
      this.changeMatchOption();
   }

   private void changeMode() {
      DefaultTableModel var1 = (DefaultTableModel)this.getCriteriaTable().getModel();

      for (int var2 = 0; var2 < var1.getRowCount(); var2++) {
         Object var3 = var1.getValueAt(var2, 0);
         if (var3 != null && (var3.equals("GROUP_START_INDEX") || var3.equals("GROUP_END_INDEX"))) {
            this.setAdvancedMode(true);
            this.criteriaChanged(null);
            return;
         }
      }

      this.setAdvancedMode(false);
      this.criteriaChanged(null);
   }

   private void changeMatchOption() {
      if (!this.isAdvancedMode()) {
         DefaultTableModel var1 = (DefaultTableModel)this.getCriteriaTable().getModel();
         Object var2 = var1.getValueAt(0, 4);
         if (var2 == null) {
            return;
         }

         for (int var3 = 1; var3 < var1.getRowCount() - 1; var3++) {
            Object var4 = var1.getValueAt(var3, 4);
            if (var4 != null && !var4.equals(var2)) {
               this.setAdvancedMode(true);
               return;
            }
         }

         if (this.getOperatorForMatchAllOption().equals(var2)) {
            this.matchAll.setSelected(true);
         } else {
            this.matchAny.setSelected(true);
         }
      }
   }

   public void removeLastCriterion() {
      this.criteriaTable1.removeLastCriterion();
   }

   public void addNewCriterion() {
      this.criteriaTable1.addNewCriterion();
   }

   public void clearAllCriterions() {
      this.criteriaTable1.clearAllCriterions();
   }

   public void setResourceBundle(ResourceBundle var1) {
      this.bundle = var1;
      this.getCriteriaTable().setResourceBundle(var1);
      this.setUpTexts();
   }

   public AttributeValueEditorComponentsTable getDefaultAttributeValueEditorComponents() {
      return this.criteriaTable1.getDefaultAttributeValueEditorComponents();
   }

   public void setDefaultAttributeValueEditorComponent(Class var1, AttributeValueEditorComponent var2) {
      this.criteriaTable1.setDefaultAttributeValueEditorComponent(var1, var2);
   }

   public ComparatorsTable getDefaultComparators() {
      return this.criteriaTable1.getDefaultComparators();
   }

   public void setDefaultComparators(Class var1, String[] var2) {
      this.criteriaTable1.setDefaultComparators(var1, var2);
   }

   public ResourceBundle getResourceBundle() {
      return this.bundle;
   }

   public String getString(String var1) {
      String var2 = null;
      if (this.bundle != null) {
         try {
            var2 = this.bundle.getString(var1);
         } catch (MissingResourceException var4) {
         }
      }

      return var2 != null && !var2.equals("") ? var2 : var1.trim();
   }

   public void attributeModelChanged(AttributeModelEvent var1) {
      this.setEnabled(this.getAttributeModel().getAttributeCount() > 0);
   }

   // $VF: synthetic method
   static void access$000(MoreFewerComponent var0, ActionEvent var1) {
      var0.advancedOptionActionPerformed(var1);
   }

   // $VF: synthetic method
   static void access$100(MoreFewerComponent var0, ActionEvent var1) {
      var0.matchAnyActionPerformed(var1);
   }

   // $VF: synthetic method
   static void access$200(MoreFewerComponent var0, ActionEvent var1) {
      var0.matchAllActionPerformed(var1);
   }

   // $VF: synthetic method
   static void access$300(MoreFewerComponent var0, ActionEvent var1) {
      var0.moveUpActionPerformed(var1);
   }

   // $VF: synthetic method
   static void access$400(MoreFewerComponent var0, ActionEvent var1) {
      var0.moveDownActionPerformed(var1);
   }

   // $VF: synthetic method
   static void access$500(MoreFewerComponent var0, ActionEvent var1) {
      var0.fewerActionPerformed(var1);
   }

   // $VF: synthetic method
   static void access$600(MoreFewerComponent var0, ActionEvent var1) {
      var0.moreActionPerformed(var1);
   }

   // $VF: synthetic method
   static void access$700(MoreFewerComponent var0, ActionEvent var1) {
      var0.clearActionPerformed(var1);
   }
}
