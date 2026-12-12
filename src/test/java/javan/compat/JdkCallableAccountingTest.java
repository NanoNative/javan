package javan.compat;

import javan.classfile.MethodRef;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.parallel.ExecutionMode.CONCURRENT;

@Execution(CONCURRENT)
final class JdkCallableAccountingTest {
    @Test
    void marksBoundedOptionalOrElseThrowSupplierAsContextLimitedUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef(
            "java/util/Optional",
            "orElseThrow",
            "(Ljava/util/function/Supplier;)Ljava/lang/Object;"
        ))).isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void objectEqualsRemainsUnknownForUnsupportedRuntimeReceivers() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Object", "equals", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksSupportedCallableAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Object", "<init>", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksObjectCloneAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef(
            "java/lang/Object",
            "clone",
            "()Ljava/lang/Object;"
        ))).isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksBooleanParseBooleanAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef(
            "java/lang/Boolean",
            "parseBoolean",
            "(Ljava/lang/String;)Z"
        ))).isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksClosedWorldClassLookupAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Class", "forName", "(Ljava/lang/String;)Ljava/lang/Class;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksClosedWorldClassLoaderLookupAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef(
            "java/lang/Class",
            "forName",
            "(Ljava/lang/String;ZLjava/lang/ClassLoader;)Ljava/lang/Class;"
        ))).isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksObjectWaitAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Object", "wait", "(J)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksObjectWaitLongIntAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Object", "wait", "(JI)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksObjectNotifyAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Object", "notify", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksObjectNotifyAllAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Object", "notifyAll", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksUnsupportedExecutorFactoryAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/Executors", "newSingleThreadExecutor", "()Ljava/util/concurrent/ExecutorService;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksInheritableThreadLocalConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/InheritableThreadLocal", "<init>", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksJfrCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("jdk/jfr/FlightRecorder", "isAvailable", "()Z")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksUnsafeCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("sun/misc/Unsafe", "getUnsafe", "()Lsun/misc/Unsafe;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringMatchesAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "matches", "(Ljava/lang/String;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringByteConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "<init>", "([B)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void randomNextBytesRemainsUnaccountedForOtherImplementations() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Random", "nextBytes", "([B)V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Random", "nextInt", "(I)I")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/random/RandomGenerator", "nextInt", "(I)I")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksStringCharsetConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "<init>", "([BLjava/nio/charset/Charset;)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksStringStringBufferConstructorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "<init>", "(Ljava/lang/StringBuffer;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringReplaceFirstAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "replaceFirst", "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringReplaceAllAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "replaceAll", "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringSplitRegexLimitAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "split", "(Ljava/lang/String;I)[Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringSplitRegexAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "split", "(Ljava/lang/String;)[Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringSplitWithDelimitersAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "splitWithDelimiters", "(Ljava/lang/String;I)[Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringFormatVarargsAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "format", "(Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringCodePointAtAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "codePointAt", "(I)I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksStringCodePointCountAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "codePointCount", "(II)I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksStringGetCharsAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "getChars", "(II[CI)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksStringGetBytesCharsetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "getBytes", "(Ljava/nio/charset/Charset;)[B")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksStringCharsAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "chars", "()Ljava/util/stream/IntStream;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringToCharArrayAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "toCharArray", "()[C")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksStringFormatLocaleVarargsAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "format", "(Ljava/util/Locale;Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringFormattedAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "formatted", "([Ljava/lang/Object;)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringToLowerCaseAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "toLowerCase", "()Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksStringToLowerCaseLocaleAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef(
            "java/lang/String",
            "toLowerCase",
            "(Ljava/util/Locale;)Ljava/lang/String;"
        ))).isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksStringToUpperCaseLocaleAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "toUpperCase", "(Ljava/util/Locale;)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringStripAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "strip", "()Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMapOfEmptyAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "of", "()Ljava/util/Map;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSetOfVarargsArrayAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "of", "([Ljava/lang/Object;)Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapOfPairAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapOfTripleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksHashMapComputeIfAbsentAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashMap", "computeIfAbsent", "(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashMapComputeIfAbsentAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashMap", "computeIfAbsent", "(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksTreeMapComputeIfAbsentAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/TreeMap", "computeIfAbsent", "(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksOptionalFlatMapAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Optional", "flatMap", "(Ljava/util/function/Function;)Ljava/util/Optional;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksOptionalOrAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Optional", "or", "(Ljava/util/function/Supplier;)Ljava/util/Optional;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashMapNewHashMapAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashMap", "newHashMap", "(I)Ljava/util/HashMap;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashMapNewLinkedHashMapAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashMap", "newLinkedHashMap", "(I)Ljava/util/LinkedHashMap;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashSetNewHashSetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashSet", "newHashSet", "(I)Ljava/util/HashSet;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashSetCapacityConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashSet", "<init>", "(I)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashSetLoadFactorConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashSet", "<init>", "(IF)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashSetNewLinkedHashSetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashSet", "newLinkedHashSet", "(I)Ljava/util/LinkedHashSet;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashSetCapacityConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashSet", "<init>", "(I)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashSetLoadFactorConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashSet", "<init>", "(IF)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCollectionAddAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collection", "add", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksCollectionAddAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collection", "addAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCollectionRemoveAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collection", "removeAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCollectionRetainAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collection", "retainAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksListRemoveAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "removeAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksListRetainAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "retainAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksArrayListRemoveAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "removeAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksArrayListRetainAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "retainAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksArrayListSizeAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "size", "()I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksArrayListIsEmptyAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "isEmpty", "()Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksArrayListContainsAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "contains", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksArrayListGetAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "get", "(I)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksArrayListGetFirstAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "getFirst", "()Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksArrayListGetLastAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "getLast", "()Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksListEndpointsAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "getFirst", "()Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "getLast", "()Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksArrayListSetAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "set", "(ILjava/lang/Object;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksListSetAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "set", "(ILjava/lang/Object;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksArrayListRemoveLastAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "removeLast", "()Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksArrayListAddFirstAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "addFirst", "(Ljava/lang/Object;)V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksArrayListAddLastAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "addLast", "(Ljava/lang/Object;)V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksListEndpointAdditionsAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "addFirst", "(Ljava/lang/Object;)V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "addLast", "(Ljava/lang/Object;)V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksArrayListRemoveAtAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "remove", "(I)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksArrayListRemoveFirstAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "removeFirst", "()Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksListEndpointRemovalsAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "removeFirst", "()Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "removeLast", "()Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksArrayListIndexOfAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "indexOf", "(Ljava/lang/Object;)I")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksArrayListLastIndexOfAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "lastIndexOf", "(Ljava/lang/Object;)I")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksArrayListRemoveObjectAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "remove", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksArrayListAddAllAtAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "addAll", "(ILjava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksListRemoveAtAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "remove", "(I)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksListIndexOfAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "indexOf", "(Ljava/lang/Object;)I")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksListLastIndexOfAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "lastIndexOf", "(Ljava/lang/Object;)I")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksListRemoveObjectAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "remove", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksListAddAllAtAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "addAll", "(ILjava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksListListIteratorAtAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "listIterator", "(I)Ljava/util/ListIterator;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAbstractListAddAtAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/AbstractList", "add", "(ILjava/lang/Object;)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAbstractListAddAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/AbstractList", "add", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksAbstractListAddAllAtAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/AbstractList", "addAll", "(ILjava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksListClearAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "clear", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksArrayListClearAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "clear", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksAbstractListClearAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/AbstractList", "clear", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksAbstractListGetAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/AbstractList", "get", "(I)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksListGetAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "get", "(I)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksAbstractListIndexOfAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/AbstractList", "indexOf", "(Ljava/lang/Object;)I")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksAbstractListIteratorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/AbstractList", "iterator", "()Ljava/util/Iterator;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAbstractListListIteratorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/AbstractList", "listIterator", "()Ljava/util/ListIterator;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAbstractListListIteratorAtAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/AbstractList", "listIterator", "(I)Ljava/util/ListIterator;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAbstractListLastIndexOfAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/AbstractList", "lastIndexOf", "(Ljava/lang/Object;)I")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksAbstractListSizeAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/AbstractList", "size", "()I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAbstractListRemoveAtAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/AbstractList", "remove", "(I)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksAbstractListSetAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/AbstractList", "set", "(ILjava/lang/Object;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksArrayListIteratorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "iterator", "()Ljava/util/Iterator;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksArrayListListIteratorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "listIterator", "()Ljava/util/ListIterator;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksArrayListListIteratorAtAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "listIterator", "(I)Ljava/util/ListIterator;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksArrayListToArrayAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "toArray", "()[Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksListIteratorPreviousAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ListIterator", "previous", "()Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksListIteratorAddAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ListIterator", "add", "(Ljava/lang/Object;)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksIteratorRemoveAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Iterator", "remove", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksIteratorForEachRemainingAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Iterator", "forEachRemaining", "(Ljava/util/function/Consumer;)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksIterableForEachAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Iterable", "forEach", "(Ljava/util/function/Consumer;)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSetAddAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "addAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSetRemoveAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "removeAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSetRetainAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "retainAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashSetAddAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashSet", "addAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashSetAddAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashSet", "addAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCollectionRemoveAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collection", "remove", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksCollectionClearAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collection", "clear", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksSetRemoveAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "remove", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksSetClearAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "clear", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksHashSetContainsAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashSet", "contains", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksHashSetRemoveAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashSet", "remove", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksHashSetContainsAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashSet", "containsAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashSetClearAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashSet", "clear", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksHashSetSizeAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashSet", "size", "()I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashSetIsEmptyAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashSet", "isEmpty", "()Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashSetIteratorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashSet", "iterator", "()Ljava/util/Iterator;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashSetToArrayAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashSet", "toArray", "()[Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashSetContainsAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashSet", "contains", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksLinkedHashSetRemoveAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashSet", "remove", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksLinkedHashSetContainsAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashSet", "containsAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashSetClearAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashSet", "clear", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksLinkedHashSetSizeAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashSet", "size", "()I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashSetIsEmptyAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashSet", "isEmpty", "()Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashSetIteratorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashSet", "iterator", "()Ljava/util/Iterator;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashSetToArrayAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashSet", "toArray", "()[Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMapOfQuadrupleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapOfQuintupleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapOfSextupleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapOfSeptupleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapOfOctupleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapOfNonupleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapOfDecupleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapOfEntriesAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "ofEntries", "([Ljava/util/Map$Entry;)Ljava/util/Map;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapContainsValueAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "containsValue", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapContainsKeyAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "containsKey", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapGetOrDefaultAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "getOrDefault",
            "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapPutIfAbsentAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "putIfAbsent",
            "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapClearAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "clear", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashMap", "clear", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapCopyOfAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "copyOf", "(Ljava/util/Map;)Ljava/util/Map;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapPutAllAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "putAll", "(Ljava/util/Map;)V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapReplaceAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "replace", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapReplaceKeyValueAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "replace", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapIsEmptyAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "isEmpty", "()Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMapSizeAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "size", "()I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMapValuesAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "values", "()Ljava/util/Collection;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMapEntryAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "entry", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map$Entry;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapEntrySetValueAsUnknownAcrossReceiverTypes() {
        final MethodRef method = new MethodRef("java/util/Map$Entry", "setValue", "(Ljava/lang/Object;)Ljava/lang/Object;");
        assertThat(JdkCallSupport.isSupported(method)).isTrue();
        assertThat(JdkCallableAccounting.status(method)).isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksHashMapCapacityConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashMap", "<init>", "(I)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashMapCapacityConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashMap", "<init>", "(I)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksConcurrentHashMapCapacityConstructorAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/ConcurrentHashMap", "<init>", "(I)V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksConcurrentHashMapMapConstructorAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/ConcurrentHashMap", "<init>", "(Ljava/util/Map;)V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksHashMapLoadFactorConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashMap", "<init>", "(IF)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashMapLoadFactorConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashMap", "<init>", "(IF)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksConcurrentHashMapLoadFactorConstructorAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/ConcurrentHashMap", "<init>", "(IF)V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksConcurrentHashMapConcurrencyLevelConstructorAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/ConcurrentHashMap", "<init>", "(IFI)V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksCollectionsEmptyListAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collections", "emptyList", "()Ljava/util/List;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCollectionsEmptySetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collections", "emptySet", "()Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCollectionsUnmodifiableCollectionAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collections", "unmodifiableCollection", "(Ljava/util/Collection;)Ljava/util/Collection;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCollectionToArrayAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collection", "toArray", "()[Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCollectionContainsAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collection", "containsAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksListToArrayAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "toArray", "()[Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksListContainsAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "containsAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSetToArrayAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "toArray", "()[Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSetContainsAllAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "containsAll", "(Ljava/util/Collection;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashSetCollectionConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashSet", "<init>", "(Ljava/util/Collection;)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashSetCollectionConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashSet", "<init>", "(Ljava/util/Collection;)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashMapMapConstructorAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashMap", "<init>", "(Ljava/util/Map;)V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksLinkedHashMapMapConstructorAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashMap", "<init>", "(Ljava/util/Map;)V")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapRemoveAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "remove", "(Ljava/lang/Object;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksHashMapRemoveAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashMap", "remove", "(Ljava/lang/Object;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksLinkedHashMapRemoveAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashMap", "remove", "(Ljava/lang/Object;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksTreeMapRemoveAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/TreeMap", "remove", "(Ljava/lang/Object;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksConcurrentHashMapRemoveAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/ConcurrentHashMap", "remove", "(Ljava/lang/Object;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksMapRemoveKeyValueAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "remove", "(Ljava/lang/Object;Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksHashMapRemoveKeyValueAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashMap", "remove", "(Ljava/lang/Object;Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksLinkedHashMapRemoveKeyValueAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashMap", "remove", "(Ljava/lang/Object;Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksTreeMapRemoveKeyValueAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/TreeMap", "remove", "(Ljava/lang/Object;Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksConcurrentHashMapRemoveKeyValueAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/ConcurrentHashMap", "remove", "(Ljava/lang/Object;Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksCollectionsUnmodifiableSetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collections", "unmodifiableSet", "(Ljava/util/Set;)Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCollectionsUnmodifiableListAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collections", "unmodifiableList", "(Ljava/util/List;)Ljava/util/List;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCollectionsSingletonSetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collections", "singleton", "(Ljava/lang/Object;)Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCollectionsSingletonListAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collections", "singletonList", "(Ljava/lang/Object;)Ljava/util/List;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCollectionsSingletonMapAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collections", "singletonMap", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCollectionsUnmodifiableMapAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collections", "unmodifiableMap", "(Ljava/util/Map;)Ljava/util/Map;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMapOfSingletonAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "of", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksSetOfEmptyAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "of", "()Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSetCopyOfAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "copyOf", "(Ljava/util/Collection;)Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksListCopyOfAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "copyOf", "(Ljava/util/Collection;)Ljava/util/List;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksListFactoriesAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "of", "()Ljava/util/List;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "of", "(Ljava/lang/Object;)Ljava/util/List;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/List", "of", "([Ljava/lang/Object;)Ljava/util/List;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksSetOfSingletonAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "of", "(Ljava/lang/Object;)Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksSetOfPairAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "of", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksSetOfTripleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksSetOfQuadrupleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksSetOfQuintupleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksSetOfSextupleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksSetOfSeptupleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksSetOfOctupleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksSetOfNonupleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksSetOfDecupleAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksBooleanEqualsAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Boolean", "equals", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksObjectsRequireNonNullElseAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Objects", "requireNonNullElse", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksObjectsIsNullAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Objects", "isNull", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksObjectsNonNullAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Objects", "nonNull", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksObjectsToStringObjectAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Objects", "toString", "(Ljava/lang/Object;)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksObjectsToStringObjectDefaultAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Objects", "toString", "(Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMapKeySetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "keySet", "()Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashMapKeySetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashMap", "keySet", "()Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashMapKeySetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashMap", "keySet", "()Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksTreeMapKeySetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/TreeMap", "keySet", "()Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksConcurrentHashMapKeySetAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/ConcurrentHashMap", "keySet", "()Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksHashMapEntrySetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashMap", "entrySet", "()Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashMapEntrySetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashMap", "entrySet", "()Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksTreeMapEntrySetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/TreeMap", "entrySet", "()Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksConcurrentHashMapEntrySetAsUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/ConcurrentHashMap", "entrySet", "()Ljava/util/Set;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void marksClassIsInstanceAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Class", "isInstance", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksStringIsBlankAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "isBlank", "()Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksFloatToRawIntBitsAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Float", "floatToRawIntBits", "(F)I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksFloatIsFiniteAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Float", "isFinite", "(F)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksDoubleIsFiniteAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Double", "isFinite", "(D)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksByteArraysEqualsAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Arrays", "equals", "([B[B)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMathAddExactLongAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Math", "addExact", "(JJ)J")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMathSubtractExactLongAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Math", "subtractExact", "(JJ)J")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMathFloorDoubleAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Math", "floor", "(D)D")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMathCeilDoubleAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Math", "ceil", "(D)D")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMathRoundFloatAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Math", "round", "(F)I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMathRoundDoubleAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Math", "round", "(D)J")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAdditionalMathExactCallsAsSupported() {
        assertThat(List.of(
            new MethodRef("java/lang/Math", "subtractExact", "(II)I"),
            new MethodRef("java/lang/Math", "incrementExact", "(I)I"),
            new MethodRef("java/lang/Math", "incrementExact", "(J)J"),
            new MethodRef("java/lang/Math", "decrementExact", "(I)I"),
            new MethodRef("java/lang/Math", "decrementExact", "(J)J"),
            new MethodRef("java/lang/Math", "negateExact", "(I)I"),
            new MethodRef("java/lang/Math", "negateExact", "(J)J")
        )).allSatisfy(method ->
            assertThat(JdkCallableAccounting.status(method)).isEqualTo(JdkCallableAccounting.Status.SUPPORTED)
        );
    }

    @Test
    void marksMathMultiplyExactLongIntAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Math", "multiplyExact", "(JI)J")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMathMultiplyExactIntAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Math", "multiplyExact", "(II)I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMathMultiplyExactLongLongAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Math", "multiplyExact", "(JJ)J")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCharSequenceLengthAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/CharSequence", "length", "()I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCharacterIsWhitespaceAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/Character", "isWhitespace", "(C)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksStringLinesAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "lines", "()Ljava/util/stream/Stream;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringIndentAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "indent", "(I)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringTranslateEscapesAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "translateEscapes", "()Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringValueOfIntAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String", "valueOf", "(I)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAwtCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/awt/Component", "setVisible", "(Z)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksSwingCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("javax/swing/JButton", "<init>", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksVectorCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("jdk/incubator/vector/ByteVector", "species", "()Ljdk/incubator/vector/VectorSpecies;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksGraalCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("jdk/graal/compiler/nodes/ValueNode", "isConstant", "()Z")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksVmciCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("jdk/vm/ci/hotspot/CompilerToVM", "shouldDebugNonSafepoints", "()Z")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksJpackageCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("jdk/jpackage/internal/ApplicationLayout", "resolveAt", "(Ljava/nio/file/Path;)Ljdk/jpackage/internal/ApplicationLayout;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksClassfileImplCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("jdk/internal/classfile/impl/DirectCodeBuilder", "receiverSlot", "()I")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksJavacCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/tools/javac/comp/Attr", "resultInfo", "(Lcom/sun/tools/javac/code/Type;Lcom/sun/tools/javac/tree/JCTree;)Lcom/sun/tools/javac/comp/Attr$ResultInfo;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksJdiCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/tools/jdi/VirtualMachineManagerImpl", "allConnectors", "()Ljava/util/List;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksAppleLafCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/apple/laf/AquaButtonUI", "createUI", "(Ljavax/swing/JComponent;)Ljavax/swing/plaf/ComponentUI;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksSoundCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/media/sound/SoftSynthesizer", "open", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksSunFontCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("sun/font/FontDesignMetrics", "charWidth", "(C)I")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksLwawtCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("sun/lwawt/LWWindowPeer", "updateInsets", "(Lsun/lwawt/PlatformWindow;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksHotspotSaCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("sun/jvm/hotspot/oops/InstanceKlass", "methods", "()Lsun/jvm/hotspot/utilities/GrowableArray;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksCldrExtCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("sun/util/resources/cldr/ext/LocaleNames_de", "getContents", "()[[Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksSunAwtCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("sun/awt/SunToolkit", "createNewAppContext", "()Lsun/awt/AppContext;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksJavadocCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("jdk/javadoc/internal/doclets/toolkit/util/Utils", "isDeprecated", "(Ljavax/lang/model/element/Element;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksJshellCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("jdk/jshell/JShell", "builder", "()Ljdk/jshell/JShell$Builder;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksInternalJshellCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("jdk/internal/jshell/tool/JShellTool", "start", "(Ljava/lang/String[])V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksBcelGenericCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/org/apache/bcel/internal/generic/InstructionList", "append", "(Lcom/sun/org/apache/bcel/internal/generic/Instruction;)Lcom/sun/org/apache/bcel/internal/generic/InstructionHandle;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksBcelClassfileCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/org/apache/bcel/internal/classfile/JavaClass", "getMethods", "()[Lcom/sun/org/apache/bcel/internal/classfile/Method;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksXercesCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/org/apache/xerces/internal/util/XMLChar", "isValid", "(I)Z")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksXmlCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/org/apache/xml/internal/security/Init", "init", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksXalanCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/org/apache/xalan/internal/lib/ExsltStrings", "align", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksJlineCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("jdk/internal/org/jline/utils/AttributedString", "toAnsi", "()Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksCommonmarkCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("jdk/internal/org/commonmark/node/Text", "getLiteral", "()Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksExampleDebugCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/tools/example/debug/tty/TTY", "main", "([Ljava/lang/String;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksXalanCompilerCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/org/apache/xalan/internal/xsltc/compiler/Parser", "createAST", "(Lcom/sun/org/apache/xalan/internal/xsltc/compiler/SyntaxTreeNode;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksXercesDomCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/org/apache/xerces/internal/dom/CoreDocumentImpl", "createElement", "(Ljava/lang/String;)Lorg/w3c/dom/Element;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksXmlDtmCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/org/apache/xml/internal/dtm/ref/DTMNodeProxy", "getNodeName", "()Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksXmlSerializerCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/org/apache/xml/internal/serializer/ToXMLStream", "startElement", "(Ljava/lang/String;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksCharsetExtCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("sun/nio/cs/ext/Big5", "contains", "(Ljava/nio/charset/Charset;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksPrintCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("sun/print/PSPrinterJob", "getXRes", "()D")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksXmlUtilsCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/org/apache/xml/internal/utils/PrefixResolverDefault", "getNamespaceForPrefix", "(Ljava/lang/String;)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksXsltcDomCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/org/apache/xalan/internal/xsltc/dom/SAXImpl", "getDocumentURI", "()Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksXercesXsCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/org/apache/xerces/internal/impl/xs/XMLSchemaValidator", "getFeatureDefault", "(Ljava/lang/String;)Ljava/lang/Boolean;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksXmlDsigDomCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("org/jcp/xml/dsig/internal/dom/DOMReference", "getDigestInputStream", "()Ljava/io/InputStream;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksJdepsCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("com/sun/tools/jdeps/JdepsTask", "run", "([Ljava/lang/String;)I")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksJlinkCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("jdk/tools/jlink/internal/JlinkTask", "run", "([Ljava/lang/String;)I")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksJconsoleCallableAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("sun/tools/jconsole/JConsole", "main", "([Ljava/lang/String;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBuilderCharSequenceConstructorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuilder", "<init>", "(Ljava/lang/CharSequence;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBuilderAppendStringBufferAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuilder", "append", "(Ljava/lang/StringBuffer;)Ljava/lang/StringBuilder;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBuilderAppendCharSequenceRangeAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuilder", "append", "(Ljava/lang/CharSequence;II)Ljava/lang/StringBuilder;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBuilderAppendCodePointAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuilder", "appendCodePoint", "(I)Ljava/lang/StringBuilder;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBuilderInsertCharSequenceAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuilder", "insert", "(ILjava/lang/CharSequence;)Ljava/lang/StringBuilder;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBuilderRepeatAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuilder", "repeat", "(II)Ljava/lang/StringBuilder;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBuilderCodePointAtAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuilder", "codePointAt", "(I)I")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBuilderCharsAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuilder", "chars", "()Ljava/util/stream/IntStream;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBuilderGetCharsAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuilder", "getChars", "(II[CI)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBufferCharSequenceConstructorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuffer", "<init>", "(Ljava/lang/CharSequence;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBufferAppendStringBufferAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuffer", "append", "(Ljava/lang/StringBuffer;)Ljava/lang/StringBuffer;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBufferAppendCharSequenceRangeAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuffer", "append", "(Ljava/lang/CharSequence;II)Ljava/lang/StringBuffer;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBufferAppendCodePointAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuffer", "appendCodePoint", "(I)Ljava/lang/StringBuffer;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBufferInsertCharSequenceAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuffer", "insert", "(ILjava/lang/CharSequence;)Ljava/lang/StringBuffer;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBufferRepeatAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuffer", "repeat", "(II)Ljava/lang/StringBuffer;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBufferCodePointAtAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuffer", "codePointAt", "(I)I")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBufferCharsAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuffer", "chars", "()Ljava/util/stream/IntStream;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringBufferGetCharsAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringBuffer", "getChars", "(II[CI)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksAbstractStringBuilderCharSequenceConstructorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/AbstractStringBuilder", "<init>", "(Ljava/lang/CharSequence;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksAbstractStringBuilderAppendStringBufferAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/AbstractStringBuilder", "append", "(Ljava/lang/StringBuffer;)Ljava/lang/AbstractStringBuilder;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksAbstractStringBuilderAppendAbstractStringBuilderAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/AbstractStringBuilder", "append", "(Ljava/lang/AbstractStringBuilder;)Ljava/lang/AbstractStringBuilder;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksAbstractStringBuilderAppendCharSequenceRangeAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/AbstractStringBuilder", "append", "(Ljava/lang/CharSequence;II)Ljava/lang/AbstractStringBuilder;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksAbstractStringBuilderAppendCodePointAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/AbstractStringBuilder", "appendCodePoint", "(I)Ljava/lang/AbstractStringBuilder;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksAbstractStringBuilderInsertCharSequenceAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/AbstractStringBuilder", "insert", "(ILjava/lang/CharSequence;)Ljava/lang/AbstractStringBuilder;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksAbstractStringBuilderRepeatAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/AbstractStringBuilder", "repeat", "(II)Ljava/lang/AbstractStringBuilder;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksAbstractStringBuilderCodePointAtAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/AbstractStringBuilder", "codePointAt", "(I)I")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksAbstractStringBuilderCharsAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/AbstractStringBuilder", "chars", "()Ljava/util/stream/IntStream;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksAbstractStringBuilderGetCharsAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/AbstractStringBuilder", "getChars", "(II[CI)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringLatin1HelperAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringLatin1", "charAt", "([BI)C")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringLatin1NestedHelperAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringLatin1$CharsSpliterator", "<init>", "([BII)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringUtf16HelperAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringUTF16", "charAt", "([BI)C")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringUtf16NestedHelperAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringUTF16$CodePointsSpliterator", "<init>", "([BII)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringConcatHelperAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringConcatHelper", "simpleConcat", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringConcatHelperNestedClassAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringConcatHelper$Concat1", "<init>", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringCodingHelperAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/StringCoding", "countNonZeroAscii", "(Ljava/lang/String;)I")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksCharacterDataBaseAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/CharacterData", "of", "(I)Ljava/lang/CharacterData;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksCharacterDataLatin1AsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/CharacterDataLatin1", "toLowerCase", "(I)I")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksCharacterData00AsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/CharacterData00", "getType", "(I)I")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksCharacterDataUndefinedAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/CharacterDataUndefined", "isDigit", "(I)Z")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksConditionalSpecialCasingAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/ConditionalSpecialCasing", "toLowerCaseEx", "(Ljava/lang/String;ILjava/util/Locale;)I")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStringCaseInsensitiveComparatorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/String$CaseInsensitiveComparator", "compare", "(Ljava/lang/String;Ljava/lang/String;)I")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksConditionalSpecialCasingEntryConstructorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/ConditionalSpecialCasing$Entry", "<init>", "(I[C[CLjava/lang/String;I)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksConditionalSpecialCasingEntryGetterAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/ConditionalSpecialCasing$Entry", "getUpperCase", "()[C")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksRegexPatternCompileAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/regex/Pattern", "compile", "(Ljava/lang/String;)Ljava/util/regex/Pattern;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksRegexPatternNestedIteratorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/regex/Pattern$1MatcherIterator", "<init>", "(Ljava/util/regex/Pattern;Ljava/lang/CharSequence;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksRegexMatcherFindAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/regex/Matcher", "find", "()Z")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksRegexAsciiAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/regex/ASCII", "isDigit", "(I)Z")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksRegexCharPredicatesAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/regex/CharPredicates", "ASCII_DIGIT", "()Ljava/util/regex/Pattern$CharPredicate;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksRegexIntHashSetAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/regex/IntHashSet", "contains", "(I)Z")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksRegexMatchResultAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/regex/MatchResult", "group", "()Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksRegexPatternSyntaxExceptionAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/regex/PatternSyntaxException", "getPattern", "()Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksRegexPrintPatternAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/regex/PrintPattern", "print", "(Ljava/lang/Object;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksFunctionApplyAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/function/Function", "apply", "(Ljava/lang/Object;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCollectionRemoveIfAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Collection", "removeIf", "(Ljava/util/function/Predicate;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksArrayListRemoveIfAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/ArrayList", "removeIf", "(Ljava/util/function/Predicate;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSupplierGetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/function/Supplier", "get", "()Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksOptionalOrElseGetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Optional", "orElseGet", "(Ljava/util/function/Supplier;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksOptionalIfPresentAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Optional", "ifPresent", "(Ljava/util/function/Consumer;)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksObjectsRequireNonNullElseGetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Objects", "requireNonNullElseGet", "(Ljava/lang/Object;Ljava/util/function/Supplier;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksPredicateTestAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/function/Predicate", "test", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksBiFunctionApplyAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/function/BiFunction", "apply", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMapComputeIfPresentAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "computeIfPresent", "(Ljava/lang/Object;Ljava/util/function/BiFunction;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashMapComputeIfPresentAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashMap", "computeIfPresent", "(Ljava/lang/Object;Ljava/util/function/BiFunction;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMapComputeAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "compute", "(Ljava/lang/Object;Ljava/util/function/BiFunction;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashMapComputeAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashMap", "compute", "(Ljava/lang/Object;Ljava/util/function/BiFunction;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksMapMergeAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Map", "merge", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/util/function/BiFunction;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashMapMergeAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashMap", "merge", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/util/function/BiFunction;)Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksStreamOfArrayAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/stream/Stream", "of", "([Ljava/lang/Object;)Ljava/util/stream/Stream;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksIntStreamRangeAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/stream/IntStream", "range", "(II)Ljava/util/stream/IntStream;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksBaseStreamIteratorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/stream/BaseStream", "iterator", "()Ljava/util/Iterator;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksCollectorsToListAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/stream/Collectors", "toList", "()Ljava/util/stream/Collector;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksZipFileStringConstructorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/zip/ZipFile", "<init>", "(Ljava/lang/String;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksZipInputStreamGetNextEntryAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/zip/ZipInputStream", "getNextEntry", "()Ljava/util/zip/ZipEntry;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksZipOutputStreamPutNextEntryAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/zip/ZipOutputStream", "putNextEntry", "(Ljava/util/zip/ZipEntry;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksCrc32UpdateByteArraySliceAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/zip/CRC32", "update", "([BII)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksDeflaterDeflateByteArraySliceAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/zip/Deflater", "deflate", "([BII)I")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksDateTimeFormatterOfPatternAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/time/format/DateTimeFormatter", "ofPattern", "(Ljava/lang/String;)Ljava/time/format/DateTimeFormatter;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksDateTimeFormatterFormatAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/time/format/DateTimeFormatter", "format", "(Ljava/time/temporal/TemporalAccessor;)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksDateTimeFormatterBuilderAppendPatternAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/time/format/DateTimeFormatterBuilder", "appendPattern", "(Ljava/lang/String;)Ljava/time/format/DateTimeFormatterBuilder;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksDateTimeParseExceptionConstructorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/time/format/DateTimeParseException", "<init>", "(Ljava/lang/String;Ljava/lang/CharSequence;I)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksDecimalStyleOfDefaultLocaleAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/time/format/DecimalStyle", "ofDefaultLocale", "()Ljava/time/format/DecimalStyle;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksBigIntegerStringConstructorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/math/BigInteger", "<init>", "(Ljava/lang/String;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksBigIntegerAddAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/math/BigInteger", "add", "(Ljava/math/BigInteger;)Ljava/math/BigInteger;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksBigDecimalStringConstructorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/math/BigDecimal", "<init>", "(Ljava/lang/String;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksBigDecimalValueOfLongAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/math/BigDecimal", "valueOf", "(J)Ljava/math/BigDecimal;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksMathContextIntRoundingConstructorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/math/MathContext", "<init>", "(ILjava/math/RoundingMode;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksCharsetForNameAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/nio/charset/Charset", "forName", "(Ljava/lang/String;)Ljava/nio/charset/Charset;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksCharsetDefaultCharsetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/nio/charset/Charset", "defaultCharset", "()Ljava/nio/charset/Charset;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCharsetEncoderEncodeCharBufferAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/nio/charset/CharsetEncoder", "encode", "(Ljava/nio/CharBuffer;)Ljava/nio/ByteBuffer;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksCharsetDecoderDecodeByteBufferAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/nio/charset/CharsetDecoder", "decode", "(Ljava/nio/ByteBuffer;)Ljava/nio/CharBuffer;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksStandardCharsetsInitializerAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/nio/charset/StandardCharsets", "<clinit>", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksAtomicIntegerDefaultConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicInteger", "<init>", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAtomicIntegerGetAndIncrementAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicInteger", "getAndIncrement", "()I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAtomicIntegerConstructorWithInitialValueAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicInteger", "<init>", "(I)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAtomicIntegerGetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicInteger", "get", "()I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAtomicIntegerSetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicInteger", "set", "(I)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAtomicReferenceCompareAndSetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicReference", "compareAndSet", "(Ljava/lang/Object;Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAtomicReferenceDefaultConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicReference", "<init>", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAtomicReferenceConstructorWithInitialValueAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicReference", "<init>", "(Ljava/lang/Object;)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAtomicBooleanSetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicBoolean", "set", "(Z)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAtomicLongSetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicLong", "set", "(J)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAtomicLongOldValueIncrementAndDecrementAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef(
            "java/util/concurrent/atomic/AtomicLong", "getAndIncrement", "()J"
        ))).isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
        assertThat(JdkCallableAccounting.status(new MethodRef(
            "java/util/concurrent/atomic/AtomicLong", "getAndDecrement", "()J"
        ))).isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAtomicReferenceGetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicReference", "get", "()Ljava/lang/Object;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAtomicReferenceSetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicReference", "set", "(Ljava/lang/Object;)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAtomicLongArraySizedConstructorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicLongArray", "<init>", "(I)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksAtomicBooleanDefaultConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicBoolean", "<init>", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAtomicBooleanGetAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicBoolean", "get", "()Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAtomicBooleanLazySetAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/atomic/AtomicBoolean", "lazySet", "(Z)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksArenaOfAutoAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/foreign/Arena", "ofAuto", "()Ljava/lang/foreign/Arena;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksMemorySegmentByteSizeAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/foreign/MemorySegment", "byteSize", "()J")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksValueLayoutWithOrderAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/foreign/ValueLayout", "withOrder", "(Ljava/nio/ByteOrder;)Ljava/lang/foreign/ValueLayout;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksFunctionDescriptorOfVoidAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/foreign/FunctionDescriptor", "ofVoid", "([Ljava/lang/foreign/MemoryLayout;)Ljava/lang/foreign/FunctionDescriptor;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksSymbolLookupFindAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/foreign/SymbolLookup", "find", "(Ljava/lang/String;)Ljava/util/Optional;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksMethodTypeDescriptorStringAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/invoke/MethodType", "descriptorString", "()Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksCallSiteTypeAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/invoke/CallSite", "type", "()Ljava/lang/invoke/MethodType;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksLambdaMetafactoryMetafactoryAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/invoke/LambdaMetafactory", "metafactory", "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void keepsStringConcatFactoryCarveOutUnknown() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/invoke/StringConcatFactory", "makeConcat", "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;")))
            .isEqualTo(JdkCallableAccounting.Status.UNKNOWN);
    }

    @Test
    void keepsInvokeThrowableConstructorsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/invoke/WrongMethodTypeException", "<init>", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksClassfileOfMethodAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/classfile/ClassFile", "of", "()Ljava/lang/classfile/ClassFile;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksOpcodeBytecodeAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/classfile/Opcode", "bytecode", "()I")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void keepsClassfileThrowableConstructorsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/classfile/constantpool/ConstantPoolException", "<init>", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSecureRandomGetInstanceAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/security/SecureRandom", "getInstance", "(Ljava/lang/String;)Ljava/security/SecureRandom;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void keepsGeneralSecurityExceptionConstructorsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/security/GeneralSecurityException", "<init>", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void keepsCertificateFactoryOutsideSecurityFamilyRejects() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/security/cert/CertificateFactory", "getInstance", "(Ljava/lang/String;)Ljava/security/cert/CertificateFactory;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void keepsCertificateExceptionConstructorsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/security/cert/CertificateException", "<init>", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksCertPathValidatorGetInstanceAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/security/cert/CertPathValidator", "getInstance", "(Ljava/lang/String;)Ljava/security/cert/CertPathValidator;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksIsoChronologyDateNowAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/time/chrono/IsoChronology", "dateNow", "()Ljava/time/chrono/LocalDate;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksHijrahDateNowAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/time/chrono/HijrahDate", "now", "()Ljava/time/chrono/HijrahDate;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksChronologyOfLocaleAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/time/chrono/Chronology", "ofLocale", "(Ljava/util/Locale;)Ljava/time/chrono/Chronology;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksLoggerGetLoggerAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/logging/Logger", "getLogger", "(Ljava/lang/String;)Ljava/util/logging/Logger;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksLogManagerGetLogManagerAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/logging/LogManager", "getLogManager", "()Ljava/util/logging/LogManager;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksFileHandlerConstructorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/logging/FileHandler", "<init>", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksIntrospectorGetBeanInfoAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/beans/Introspector", "getBeanInfo", "(Ljava/lang/Class;)Ljava/beans/BeanInfo;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksPropertyChangeSupportConstructorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/beans/PropertyChangeSupport", "<init>", "(Ljava/lang/Object;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void keepsIntrospectionExceptionConstructorsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/beans/IntrospectionException", "<init>", "(Ljava/lang/String;)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksReentrantLockConstructorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/locks/ReentrantLock", "<init>", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksConditionAwaitAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/locks/Condition", "await", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void keepsLockSupportParkSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/concurrent/locks/LockSupport", "park", "()V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksFormatFormatObjectAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/text/Format", "format", "(Ljava/lang/Object;)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksNumberFormatGetInstanceAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/text/NumberFormat", "getInstance", "()Ljava/text/NumberFormat;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksDecimalFormatPatternConstructorAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/text/DecimalFormat", "<init>", "(Ljava/lang/String;)V")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksDateFormatGetDateInstanceAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/text/DateFormat", "getDateInstance", "()Ljava/text/DateFormat;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksMessageFormatVarargsFormatAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/text/MessageFormat", "format", "(Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksModuleDescriptorNameAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/module/ModuleDescriptor", "name", "()Ljava/lang/String;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksModuleFinderOfSystemAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/module/ModuleFinder", "ofSystem", "()Ljava/lang/module/ModuleFinder;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksModuleReferenceLocationAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/module/ModuleReference", "location", "()Ljava/util/Optional;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksConfigurationResolveAsExplicitRejected() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/lang/module/Configuration", "resolve", "(Ljava/lang/module/ModuleFinder;Ljava/lang/module/ModuleFinder;Ljava/util/Collection;)Ljava/lang/module/Configuration;")))
            .isEqualTo(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksSocketInetAddressPortConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "<init>", "(Ljava/net/InetAddress;I)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksServerSocketPortBacklogConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/ServerSocket", "<init>", "(II)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksServerSocketPortBacklogAddressConstructorAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/ServerSocket", "<init>", "(IILjava/net/InetAddress;)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksServerSocketGetInetAddressAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/ServerSocket", "getInetAddress", "()Ljava/net/InetAddress;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksServerSocketGetReuseAddressAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/ServerSocket", "getReuseAddress", "()Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksServerSocketGetSoTimeoutAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/ServerSocket", "getSoTimeout", "()I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksServerSocketGetReceiveBufferSizeAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/ServerSocket", "getReceiveBufferSize", "()I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksServerSocketSetSoTimeoutAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/ServerSocket", "setSoTimeout", "(I)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksServerSocketSetReceiveBufferSizeAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/ServerSocket", "setReceiveBufferSize", "(I)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksServerSocketSetReuseAddressAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/ServerSocket", "setReuseAddress", "(Z)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksServerSocketGetLocalSocketAddressAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/ServerSocket", "getLocalSocketAddress", "()Ljava/net/SocketAddress;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSocketGetTcpNoDelayAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "getTcpNoDelay", "()Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSocketSetTcpNoDelayAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "setTcpNoDelay", "(Z)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSocketGetKeepAliveAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "getKeepAlive", "()Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSocketGetReuseAddressAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "getReuseAddress", "()Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSocketGetReceiveBufferSizeAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "getReceiveBufferSize", "()I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSocketGetSendBufferSizeAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "getSendBufferSize", "()I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSocketGetSoTimeoutAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "getSoTimeout", "()I")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSocketSetSoTimeoutAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "setSoTimeout", "(I)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSocketSetReuseAddressAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "setReuseAddress", "(Z)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSocketSetReceiveBufferSizeAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "setReceiveBufferSize", "(I)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSocketSetSendBufferSizeAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "setSendBufferSize", "(I)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSocketSetKeepAliveAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "setKeepAlive", "(Z)V")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSocketGetLocalAddressAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "getLocalAddress", "()Ljava/net/InetAddress;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSocketGetLocalSocketAddressAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "getLocalSocketAddress", "()Ljava/net/SocketAddress;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSocketGetRemoteSocketAddressAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/Socket", "getRemoteSocketAddress", "()Ljava/net/SocketAddress;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksInetAddressGetByNameAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/InetAddress", "getByName", "(Ljava/lang/String;)Ljava/net/InetAddress;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksInetAddressGetAllByNameAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/net/InetAddress", "getAllByName", "(Ljava/lang/String;)[Ljava/net/InetAddress;")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSetEqualsAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/Set", "equals", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksAbstractSetEqualsAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/AbstractSet", "equals", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksHashSetEqualsAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/HashSet", "equals", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksLinkedHashSetEqualsAsSupported() {
        assertThat(JdkCallableAccounting.status(new MethodRef("java/util/LinkedHashSet", "equals", "(Ljava/lang/Object;)Z")))
            .isEqualTo(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksSecureRandomDefaultConstructionAndByteGenerationAsSupported() {
        assertThat(List.of(
            JdkCallableAccounting.status(new MethodRef("java/security/SecureRandom", "<init>", "()V")),
            JdkCallableAccounting.status(new MethodRef("java/security/SecureRandom", "nextBytes", "([B)V"))
        )).containsExactly(
            JdkCallableAccounting.Status.SUPPORTED,
            JdkCallableAccounting.Status.SUPPORTED
        );
    }

    @Test
    void marksSecureRandomProviderAndSeedApisAsExplicitRejected() {
        assertThat(List.of(
            JdkCallableAccounting.status(new MethodRef(
                "java/security/SecureRandom",
                "getInstance",
                "(Ljava/lang/String;)Ljava/security/SecureRandom;"
            )),
            JdkCallableAccounting.status(new MethodRef("java/security/SecureRandom", "<init>", "([B)V")),
            JdkCallableAccounting.status(new MethodRef("java/security/SecureRandom", "setSeed", "(J)V"))
        )).containsOnly(JdkCallableAccounting.Status.EXPLICIT_REJECTED);
    }

    @Test
    void marksUuidRandomGenerationAndTextAsSupported() {
        assertThat(List.of(
            JdkCallableAccounting.status(new MethodRef("java/util/UUID", "randomUUID", "()Ljava/util/UUID;")),
            JdkCallableAccounting.status(new MethodRef("java/util/UUID", "toString", "()Ljava/lang/String;"))
        )).containsOnly(JdkCallableAccounting.Status.SUPPORTED);
    }

    @Test
    void marksBasicBase64EncodingAndDecodingAsSupported() {
        assertThat(List.of(
            JdkCallableAccounting.status(new MethodRef("java/util/Base64", "getEncoder", "()Ljava/util/Base64$Encoder;")),
            JdkCallableAccounting.status(new MethodRef("java/util/Base64", "getDecoder", "()Ljava/util/Base64$Decoder;")),
            JdkCallableAccounting.status(new MethodRef("java/util/Base64$Encoder", "encode", "([B)[B")),
            JdkCallableAccounting.status(new MethodRef("java/util/Base64$Encoder", "encodeToString", "([B)Ljava/lang/String;")),
            JdkCallableAccounting.status(new MethodRef("java/util/Base64$Decoder", "decode", "([B)[B")),
            JdkCallableAccounting.status(new MethodRef("java/util/Base64$Decoder", "decode", "(Ljava/lang/String;)[B"))
        )).containsOnly(JdkCallableAccounting.Status.SUPPORTED);
    }
}
