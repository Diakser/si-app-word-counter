package com.si.ui.tab;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.router.Route;

import java.util.List;

@Route("word-counter")
public class WordCounterTab extends VerticalLayout {

    private final LlmWordService llmWordService = new LlmWordService();

    private final TextArea inputTextArea = new TextArea("Wklej tekst do analizy");
    private final Button analyzeButton = new Button("Analizuj tekst");
    private final Grid<WordCountResult> resultGrid = new Grid<>(WordCountResult.class, false);
    private final Paragraph info = new Paragraph();

    public WordCounterTab() {
        buildView();
    }

    private void buildView() {
        setSizeFull();
        setPadding(true);
        setSpacing(true);

        H2 title = new H2("Analiza najczęściej używanych słów");

        Paragraph description = new Paragraph(
                "Wklej tekst, a aplikacja przez LLM sprowadzi słowa do form podstawowych i policzy ich wystąpienia."
        );

        inputTextArea.setWidthFull();
        inputTextArea.setHeight("300px");
        inputTextArea.setPlaceholder("Przykład: Lubię psy. Mój pies biegał za psem. Robiłem to, co robię codziennie.");

        resultGrid.addColumn(WordCountResult::getWord)
                .setHeader("Forma podstawowa słowa")
                .setAutoWidth(true);

        resultGrid.addColumn(WordCountResult::getCount)
                .setHeader("Liczba wystąpień")
                .setAutoWidth(true);

        resultGrid.setWidthFull();
        resultGrid.setHeight("400px");

        analyzeButton.addClickListener(event -> analyzeText());

        add(
                title,
                description,
                inputTextArea,
                analyzeButton,
                info,
                resultGrid
        );
    }

    private void analyzeText() {
        String text = inputTextArea.getValue();

        if (text == null || text.isBlank()) {
            Notification.show("Najpierw wklej tekst.");
            return;
        }

        analyzeButton.setEnabled(false);
        analyzeButton.setText("Analizuję...");

        try {
            List<WordCountResult> results = llmWordService.analyzeText(text);

            resultGrid.setItems(results);
            info.setText("Znaleziono " + results.size() + " różnych słów po sprowadzeniu do form podstawowych.");

        } catch (Exception e) {
            Notification.show("Błąd: " + e.getMessage(), 8000, Notification.Position.MIDDLE);
            e.printStackTrace();
        } finally {
            analyzeButton.setEnabled(true);
            analyzeButton.setText("Analizuj tekst");
        }
    }
}