package com.prova.followup;

import com.prova.scoring.TurkishText;
import java.util.List;
import java.util.Optional;

/** Used without an API key: asks for whatever a simple marker search does not find in the answer. */
public class MockFollowUpGenerator implements FollowUpGenerator {

    static final String ASK_EXAMPLE = "Bunu yaşadığın somut bir örnekle anlatır mısın?";
    static final String ASK_RESULT = "Peki bunun sonucu ne oldu, rakamla ifade edebilir misin?";
    static final String ASK_LESSON = "Bugün aynı durumla karşılaşsan neyi farklı yapardın?";

    private static final List<String> EXAMPLE_MARKERS = List.of("örneğin", "mesela", "projemde", "projede");
    private static final List<String> RESULT_MARKERS = List.of("sonuç", "sonucunda", "böylece", "yüzde", "yarıya");

    @Override
    public Optional<String> generate(Request request) {
        String answer = TurkishText.lower(request.answer());
        if (EXAMPLE_MARKERS.stream().noneMatch(answer::contains)) {
            return Optional.of(ASK_EXAMPLE);
        }
        return Optional.of(RESULT_MARKERS.stream().noneMatch(answer::contains) ? ASK_RESULT : ASK_LESSON);
    }

    @Override
    public String processorName() {
        return null;
    }
}
