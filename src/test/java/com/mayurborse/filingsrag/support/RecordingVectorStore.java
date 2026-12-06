package com.mayurborse.filingsrag.support;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;

/** Passes every call to a real store and remembers the calls, so tests can check them. */
public class RecordingVectorStore implements VectorStore {

    private final VectorStore delegate;
    public final List<Integer> addBatchSizes = new ArrayList<>();
    public final List<Filter.Expression> deleteFilters = new ArrayList<>();
    public final List<SearchRequest> searches = new ArrayList<>();

    public RecordingVectorStore(VectorStore delegate) {
        this.delegate = delegate;
    }

    @Override
    public void add(List<Document> documents) {
        addBatchSizes.add(documents.size());
        delegate.add(documents);
    }

    @Override
    public void delete(List<String> idList) {
        delegate.delete(idList);
    }

    @Override
    public void delete(Filter.Expression filterExpression) {
        deleteFilters.add(filterExpression);
        delegate.delete(filterExpression);
    }

    @Override
    public List<Document> similaritySearch(SearchRequest request) {
        searches.add(request);
        return delegate.similaritySearch(request);
    }
}
