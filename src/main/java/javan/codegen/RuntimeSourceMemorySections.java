package javan.codegen;

import javan.compat.JdkCallSupport;

final class RuntimeSourceMemorySections {
    private static final String SOURCE_HEAP_HEAD = """
        typedef struct javan_allocation_node {
            void* value;
            void* base;
            unsigned long size;
            int kind;
            int type_id;
            int collectible;
            int runtime_kind;
            unsigned int mark;
            const char* array_class_name;
            struct javan_allocation_node* next;
        } javan_allocation_node;

        typedef struct {
            void* value;
            void* base;
            unsigned long size;
            int kind;
            int type_id;
            int collectible;
            int runtime_kind;
            const char* array_class_name;
        } javan_allocation_metadata;

        typedef struct {
            unsigned long long magic;
            unsigned long size;
        } javan_export_header;

        #define JAVAN_EXPORT_ALLOCATION_MAGIC 0x4a4156414e454650ULL
        #define JAVAN_HEAP_KIND_RUNTIME 1
        #define JAVAN_HEAP_KIND_OBJECT 2
        #define JAVAN_HEAP_KIND_ARRAY 3
        #define JAVAN_HEAP_KIND_EXPORT 4
        #define JAVAN_RUNTIME_KIND_NONE 0
        #define JAVAN_RUNTIME_KIND_OBJECT_LIST 1
        #define JAVAN_RUNTIME_KIND_OBJECT_ITERATOR 2
        #define JAVAN_RUNTIME_KIND_OBJECT_MAP 3
        #define JAVAN_RUNTIME_KIND_OPTIONAL 4
        #define JAVAN_RUNTIME_KIND_STRING 5
        #define JAVAN_RUNTIME_KIND_PROCESS_RESULT 6
        #define JAVAN_RUNTIME_KIND_STRING_BUILDER 7
        #define JAVAN_RUNTIME_KIND_OWNED_BUFFER 8
        #define JAVAN_RUNTIME_KIND_INET_ADDRESS 9
        #define JAVAN_RUNTIME_KIND_INET_SOCKET_ADDRESS 10
        #define JAVAN_RUNTIME_KIND_SOCKET 11
        #define JAVAN_RUNTIME_KIND_SERVER_SOCKET 12
        #define JAVAN_RUNTIME_KIND_SOCKET_INPUT_STREAM 13
        #define JAVAN_RUNTIME_KIND_SOCKET_OUTPUT_STREAM 14
        #define JAVAN_RUNTIME_KIND_URI 15
        #define JAVAN_RUNTIME_KIND_HTTP_CLIENT 16
        #define JAVAN_RUNTIME_KIND_HTTP_REQUEST_BUILDER 17
        #define JAVAN_RUNTIME_KIND_HTTP_REQUEST 18
        #define JAVAN_RUNTIME_KIND_HTTP_BODY_HANDLER 19
        #define JAVAN_RUNTIME_KIND_HTTP_RESPONSE 20
        #define JAVAN_RUNTIME_KIND_HTTP_BODY_PUBLISHER 21
        #define JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_BUILDER 22
        #define JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_FACTORY 23
        #define JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_EXECUTOR 24
        #define JAVAN_RUNTIME_KIND_CLASS 25
        #define JAVAN_RUNTIME_KIND_SCHEDULED_THREAD_POOL_EXECUTOR 26
        #define JAVAN_RUNTIME_KIND_ATOMIC_LONG 27
        #define JAVAN_RUNTIME_KIND_ATOMIC_BOOLEAN 28
        #ifndef JAVAN_RUNTIME_KIND_MATERIALIZED_LAMBDA
        #define JAVAN_RUNTIME_KIND_MATERIALIZED_LAMBDA 29
        #endif
        #define JAVAN_RUNTIME_KIND_MAP_ENTRY 30
        #define JAVAN_RUNTIME_KIND_ATOMIC_INTEGER 31
        #define JAVAN_RUNTIME_KIND_ATOMIC_REFERENCE 32
        #define JAVAN_RUNTIME_KIND_RESOURCE_INPUT_STREAM 33
        #define JAVAN_RUNTIME_KIND_THROWABLE_STATE 34
        #define JAVAN_RUNTIME_KIND_CAUGHT_THROWABLE 35
        #define JAVAN_RUNTIME_KIND_SECURE_RANDOM 36
        #define JAVAN_RUNTIME_KIND_UUID 37
        #define JAVAN_RUNTIME_KIND_METHOD 38
        #define JAVAN_RUNTIME_KIND_SERVICE_LOADER 39
        #define JAVAN_RUNTIME_KIND_SERVICE_ITERATOR 40
        #define JAVAN_RUNTIME_KIND_HTTP_SERVER 41
        #define JAVAN_RUNTIME_KIND_HTTP_EXCHANGE 42
        #define JAVAN_RUNTIME_KIND_HTTP_EXCHANGE_OUTPUT_STREAM 43
        #define JAVAN_RUNTIME_KIND_HTTP_CONTEXT 44
        #define JAVAN_RUNTIME_KIND_HTTP_HEADERS 45
        #define JAVAN_RUNTIME_KIND_HTTP_EXCHANGE_INPUT_STREAM 46
        #define JAVAN_RUNTIME_KIND_PLAIN_OBJECT 47
        #define JAVAN_RUNTIME_KIND_CONSTRUCTOR 48
        #define JAVAN_RUNTIME_KIND_FIELD 49
        #define JAVAN_SERVICE_LOADER_MAGIC 0x4a534c44
        #define JAVAN_SERVICE_ITERATOR_MAGIC 0x4a534954
        #define JAVAN_LIST_VIEW_UNMODIFIABLE 1
        #define JAVAN_LIST_VIEW_SET 2
        #define JAVAN_LIST_EMPTY_COLLECTION 4
        #define JAVAN_LIST_REJECT_NULL_SEARCH 8
        #define JAVAN_LIST_SINGLETON_COLLECTION 16
        #define JAVAN_LIST_VIEW_MAP_KEYS 32
        #define JAVAN_LIST_VIEW_MAP_VALUES 64
        #define JAVAN_LIST_VIEW_MAP_ENTRIES 128
        #define JAVAN_LIST_VIEW_MAP (JAVAN_LIST_VIEW_MAP_KEYS | JAVAN_LIST_VIEW_MAP_VALUES | JAVAN_LIST_VIEW_MAP_ENTRIES)
        #define JAVAN_MAP_VIEW_UNMODIFIABLE 1
        #define JAVAN_MAP_REJECT_NULL_QUERY 2
        #define JAVAN_MAP_EMPTY_COLLECTION 4
        #define JAVAN_MAP_SINGLETON_COLLECTION 8
        #define JAVAN_MAP_TABLE_INITIALIZED 16
        #define JAVAN_MAP_SORTED 32
        #define JAVAN_BUILTIN_INSTANCEOF_COLLECTION 1
        #define JAVAN_BUILTIN_INSTANCEOF_MAP 2
        #define JAVAN_BUILTIN_INSTANCEOF_MAP_ENTRY 3
        #define JAVAN_BUILTIN_INSTANCEOF_OBJECT_ARRAY 4
        #define JAVAN_BUILTIN_INSTANCEOF_INT_ARRAY 5
        #define JAVAN_BUILTIN_INSTANCEOF_LONG_ARRAY 6
        #define JAVAN_BUILTIN_INSTANCEOF_FLOAT_ARRAY 7
        #define JAVAN_BUILTIN_INSTANCEOF_DOUBLE_ARRAY 8
        #define JAVAN_BUILTIN_INSTANCEOF_BYTE_ARRAY 9
        #define JAVAN_BUILTIN_INSTANCEOF_BOOLEAN_ARRAY 10
        #define JAVAN_BUILTIN_INSTANCEOF_SHORT_ARRAY 11
        #define JAVAN_BUILTIN_INSTANCEOF_CHAR_ARRAY 12

        typedef struct javan_object_list {
            int magic;
            int length;
            int capacity;
            int immutable;
            int mod_count;
            int view_flags;
            int reserved;
            struct javan_object_list* backing;
            void** values;
        } javan_object_list;

        typedef struct {
            int magic;
            int index;
            int expected_mod_count;
            int reserved;
            int next_ready;
            javan_object_list* list;
            void* last_value;
            void* next_value;
            void* next_key;
        } javan_object_iterator;

        typedef void* (*javan_service_provider_resolver)(int service_type_id, int provider_index);
        typedef int (*javan_service_provider_counter)(int service_type_id);

        typedef struct {
            int magic;
            int service_type_id;
            int provider_count;
            void* providers;
            javan_service_provider_resolver resolver;
        } javan_service_loader;

        typedef struct {
            int magic;
            int index;
            javan_service_loader* loader;
        } javan_service_iterator;

        typedef struct javan_object_map {
            int magic;
            int length;
            int capacity;
            int initial_capacity;
            int immutable;
            int concurrent;
            int mod_count;
            int view_flags;
            int enum_key_type_id;
            int index_capacity;
            int indexed_length;
            struct javan_object_map* backing;
            void** keys;
            void** values;
            int* key_hashes;
            int* index_buckets;
        } javan_object_map;

        typedef struct {
            int magic;
            int length;
            int byte_length;
            int capacity;
            int byte_capacity;
            char* values;
        } javan_string_builder;

        typedef struct {
            int magic;
            int present;
            int reserved0;
            int reserved1;
            void* value;
        } javan_optional;

        typedef struct {
            int magic;
            int counter_mode;
            int closed;
            int inherit_inheritable_thread_locals;
            long long next_counter;
            void* fixed_name;
            void* counter_prefix;
        } javan_virtual_thread_name_state;

        typedef struct {
            int magic;
            int closed;
            int reserved0;
            int reserved1;
            void* factory;
            javan_object_list* threads;
        } javan_virtual_thread_executor_state;

        typedef struct {
            int magic;
            int core_pool_size;
            int closed;
            int reserved0;
            void* thread_factory;
            void* rejected_execution_handler;
            javan_object_list* threads;
        } javan_scheduled_thread_pool_executor_state;

        typedef struct {
            int magic;
            int reserved0;
            long long value;
        } javan_atomic_long_state;

        typedef struct {
            int magic;
            int value;
            int reserved0;
        } javan_atomic_integer_state;

        typedef struct {
            int magic;
            int value;
            int reserved0;
            int reserved1;
        } javan_atomic_boolean_state;

        typedef struct {
            int magic;
            /* Literals can be borrowed; tracked values still require heap validation. */
            int value_is_managed;
            void* value;
        } javan_atomic_reference_state;

        typedef struct {
            int magic;
            int reserved0;
        } javan_secure_random_state;

        typedef struct {
            int magic;
            int reserved0;
            unsigned char bytes[16];
        } javan_uuid_state;

        typedef struct {
            int magic;
            int builtin_kind;
            int reserved0;
            int reserved1;
        } javan_datetime_formatter_state;

        typedef struct {
            int magic;
            int stage;
            int reserved0;
            int reserved1;
        } javan_datetime_formatter_builder_state;

        typedef struct {
            int magic;
            int style_kind;
            int reserved0;
            int reserved1;
        } javan_text_style_state;

        typedef struct {
            int magic;
            int locale_kind;
            int reserved0;
            int reserved1;
        } javan_locale_state;

        typedef struct {
            int magic;
            int charset_kind;
            int reserved0;
            int reserved1;
        } javan_charset_state;

        typedef struct {
            int magic;
            int target_id;
            int capture_count;
            void** captures;
        } javan_materialized_lambda_state;

        typedef struct {
            int magic;
            int exact_type_id;
            int is_enum;
            int is_array;
            int assignable_count;
            int* assignable_type_ids;
            const char* binary_name;
        } javan_runtime_class_state;

        typedef struct {
            int magic;
            int map_index;
            int expected_mod_count;
            void* key;
            void* value;
            javan_object_map* backing;
        } javan_map_entry_state;

        typedef struct {
            int magic;
            int reserved0;
            int reserved1;
            int reserved2;
            char* host_address;
            char* host_name;
            char* canonical_host_name;
        } javan_inet_address;

        typedef struct {
            int magic;
            int port;
            int reserved0;
            int reserved1;
            javan_inet_address* address;
        } javan_inet_socket_address;

        typedef struct {
            int magic;
            javan_socket_handle fd;
            int connected;
            int closed;
            int bound;
            int input_shutdown;
            int output_shutdown;
            int so_linger;
            int oob_inline;
            int traffic_class;
            int local_port;
            int remote_port;
            int so_timeout;
            int tcp_no_delay;
            int keep_alive;
            int reuse_address;
            int receive_buffer_size;
            int send_buffer_size;
            javan_inet_address* local_address;
            javan_inet_address* remote_address;
        } javan_socket;

        typedef struct {
            int magic;
            javan_socket_handle fd;
            int bound;
            int closed;
            int local_port;
            int so_timeout;
            int reuse_address;
            int receive_buffer_size;
            javan_inet_address* local_address;
        } javan_server_socket;

        typedef struct {
            int magic;
            int reserved0;
            int reserved1;
            int reserved2;
            javan_socket* socket;
        } javan_socket_input_stream_value;

        typedef struct {
            int magic;
            int reserved0;
            int reserved1;
            int reserved2;
            javan_socket* socket;
        } javan_socket_output_stream_value;

        typedef struct {
            int magic;
            int position;
            int length;
            int reserved0;
            void* bytes;
        } javan_byte_input_stream_value;

        typedef struct {
            int magic;
            int port;
            int reserved0;
            int reserved1;
            char* scheme;
            char* host;
            char* target;
        } javan_uri_value;

        typedef struct {
            int magic;
            int reserved0;
            int reserved1;
            int reserved2;
        } javan_http_client_value;

        typedef struct {
            int magic;
            int method;
            int reserved0;
            int reserved1;
            javan_uri_value* uri;
            javan_object_list* headers;
            void* body;
        } javan_http_request_builder_value;

        typedef struct {
            int magic;
            int method;
            int reserved0;
            int reserved1;
            javan_uri_value* uri;
            javan_object_list* headers;
            void* body;
        } javan_http_request_value;

        typedef struct {
            int magic;
            int kind;
            int reserved0;
            int reserved1;
            void* value;
        } javan_http_body_publisher_value;

        typedef struct {
            int magic;
            int kind;
            int reserved0;
            int reserved1;
        } javan_http_body_handler_value;

        typedef struct {
            int magic;
            int status_code;
            int reserved0;
            int reserved1;
            void* body;
        } javan_http_response_value;

        typedef struct {
            int magic;
            int started;
            int stopped;
            int context_registered;
            javan_server_socket* socket;
            char* path;
            void* handler;
            void* worker;
            void* active_exchange;
        } javan_http_server_value;

        typedef struct {
            int magic;
            javan_http_server_value* server;
        } javan_http_context_value;

        typedef struct {
            int magic;
            int response_headers_sent;
            int closed;
            int chunked;
            int write_active;
            int close_requested;
            long long response_length;
            long long response_written;
            javan_socket* socket;
            void* request_method;
            void* request_uri;
            void* request_headers;
            void* request_body;
            void* response_body;
        } javan_http_exchange_value;

        typedef struct {
            int magic;
            void* request;
        } javan_http_headers_value;

        typedef struct {
            int magic;
            int reserved0;
            int reserved1;
            int reserved2;
            javan_http_exchange_value* exchange;
        } javan_http_exchange_output_stream_value;

        #define JAVAN_OBJECT_LIST_MAGIC 0x4a4c5354
        #define JAVAN_OBJECT_ITERATOR_MAGIC 0x4a495452
        #define JAVAN_OBJECT_MAP_MAGIC 0x4a4d4150
        #define JAVAN_STRING_BUILDER_MAGIC 0x4a53424c
        #define JAVAN_OPTIONAL_MAGIC 0x4a4f5054
        #define JAVAN_INET_ADDRESS_MAGIC 0x4a494144
        #define JAVAN_INET_SOCKET_ADDRESS_MAGIC 0x4a495341
        #define JAVAN_SOCKET_MAGIC 0x4a534f43
        #define JAVAN_SERVER_SOCKET_MAGIC 0x4a535352
        #define JAVAN_SOCKET_INPUT_STREAM_MAGIC 0x4a534953
        #define JAVAN_SOCKET_OUTPUT_STREAM_MAGIC 0x4a534f53
        #define JAVAN_RESOURCE_INPUT_STREAM_MAGIC 0x4a525349
        #define JAVAN_URI_MAGIC 0x4a555249
        #define JAVAN_HTTP_CLIENT_MAGIC 0x4a485443
        #define JAVAN_HTTP_REQUEST_BUILDER_MAGIC 0x4a485442
        #define JAVAN_HTTP_REQUEST_MAGIC 0x4a485452
        #define JAVAN_HTTP_BODY_PUBLISHER_MAGIC 0x4a485450
        #define JAVAN_HTTP_BODY_HANDLER_MAGIC 0x4a485448
        #define JAVAN_HTTP_RESPONSE_MAGIC 0x4a485453
        #define JAVAN_HTTP_SERVER_MAGIC 0x4a485356
        #define JAVAN_HTTP_CONTEXT_MAGIC 0x4a485443
        #define JAVAN_HTTP_EXCHANGE_MAGIC 0x4a485845
        #define JAVAN_HTTP_EXCHANGE_OUTPUT_STREAM_MAGIC 0x4a48584f
        #define JAVAN_HTTP_HEADERS_MAGIC 0x4a485848
        #define JAVAN_HTTP_EXCHANGE_INPUT_STREAM_MAGIC 0x4a485849
        #define JAVAN_VIRTUAL_THREAD_BUILDER_MAGIC 0x4a565442
        #define JAVAN_VIRTUAL_THREAD_FACTORY_MAGIC 0x4a565446
        #define JAVAN_VIRTUAL_THREAD_EXECUTOR_MAGIC 0x4a565445
        #define JAVAN_RUNTIME_CLASS_MAGIC 0x4a434c53
        #define JAVAN_SCHEDULED_THREAD_POOL_EXECUTOR_MAGIC 0x4a535045
        #define JAVAN_ATOMIC_LONG_MAGIC 0x4a41544c
        #define JAVAN_ATOMIC_BOOLEAN_MAGIC 0x4a415442
        #define JAVAN_MATERIALIZED_LAMBDA_MAGIC 0x4a4d4c44
        #define JAVAN_MATERIALIZED_LAMBDA_MAX_CAPTURES 255
        #define JAVAN_MAP_ENTRY_MAGIC 0x4a4d454e
        #define JAVAN_ATOMIC_INTEGER_MAGIC 0x4a415449
        #define JAVAN_ATOMIC_REFERENCE_MAGIC 0x4a415452
        #define JAVAN_SECURE_RANDOM_MAGIC 0x4a53524e
        #define JAVAN_UUID_MAGIC 0x4a555549
        #define JAVAN_DATE_TIME_FORMATTER_MAGIC 0x4a445446
        #define JAVAN_DATE_TIME_FORMATTER_BUILDER_MAGIC 0x4a445442
        #define JAVAN_TEXT_STYLE_MAGIC 0x4a545354
        #define JAVAN_LOCALE_MAGIC 0x4a4c434c
        #define JAVAN_CHARSET_MAGIC 0x4a435354
        #define JAVAN_DATE_TIME_TEXT_STYLE_SHORT 1
        #define JAVAN_LOCALE_ENGLISH 1
        #define JAVAN_LOCALE_ROOT 2
        #define JAVAN_CHARSET_UTF8 1
        #define JAVAN_DATE_TIME_BUILDER_STAGE_NEW 0
        #define JAVAN_DATE_TIME_BUILDER_STAGE_CASE_INSENSITIVE 1
        #define JAVAN_DATE_TIME_BUILDER_STAGE_PATTERN_HEAD 2
        #define JAVAN_DATE_TIME_BUILDER_STAGE_ZONE_TEXT 3
        #define JAVAN_DATE_TIME_BUILDER_STAGE_PATTERN_TAIL 4
        #define JAVAN_DATE_TIME_FORMATTER_ISO_ZONED_DATE_TIME 1
        #define JAVAN_DATE_TIME_FORMATTER_ISO_OFFSET_DATE_TIME 2
        #define JAVAN_DATE_TIME_FORMATTER_ISO_ORDINAL_DATE 3
        #define JAVAN_DATE_TIME_FORMATTER_RFC_1123_DATE_TIME 4
        #define JAVAN_DATE_TIME_FORMATTER_ISO_LOCAL_DATE_TIME 5
        #define JAVAN_DATE_TIME_FORMATTER_ISO_OFFSET_DATE 6
        #define JAVAN_DATE_TIME_FORMATTER_ISO_LOCAL_TIME 7
        #define JAVAN_DATE_TIME_FORMATTER_ISO_OFFSET_TIME 8
        #define JAVAN_DATE_TIME_FORMATTER_ISO_LOCAL_DATE 9
        #define JAVAN_DATE_TIME_FORMATTER_BASIC_ISO_DATE 10
        #define JAVAN_DATE_TIME_FORMATTER_ISO_DATE_TIME 11
        #define JAVAN_DATE_TIME_FORMATTER_ISO_INSTANT 12
        #define JAVAN_DATE_TIME_FORMATTER_ISO_DATE 13
        #define JAVAN_DATE_TIME_FORMATTER_ISO_TIME 14
        #define JAVAN_DATE_TIME_FORMATTER_ISO_WEEK_DATE 15
        #define JAVAN_DATE_TIME_FORMATTER_DATE_TO_STRING 16
        #define JAVAN_HTTP_METHOD_GET 1
        #define JAVAN_HTTP_METHOD_POST 2
        #define JAVAN_HTTP_METHOD_PUT 3
        #define JAVAN_HTTP_BODY_KIND_STRING 1
        #define JAVAN_HTTP_BODY_KIND_BYTE_ARRAY 2
        #define JAVAN_CLASS_EXACT_STRING -2001
        #define JAVAN_CLASS_EXACT_OBJECT -2002
        #define JAVAN_CLASS_EXACT_CLASS -2003
        #define JAVAN_CLASS_EXACT_CLASS_LOADER -2004
        #define JAVAN_CLASS_EXACT_ARRAY_LIST -2005
        #define JAVAN_CLASS_EXACT_HASH_MAP -2006
        #define JAVAN_CLASS_EXACT_PRIMITIVE_BOOLEAN -2007
        #define JAVAN_CLASS_EXACT_PRIMITIVE_BYTE -2008
        #define JAVAN_CLASS_EXACT_PRIMITIVE_SHORT -2009
        #define JAVAN_CLASS_EXACT_PRIMITIVE_CHAR -2010
        #define JAVAN_CLASS_EXACT_PRIMITIVE_INT -2011
        #define JAVAN_CLASS_EXACT_PRIMITIVE_LONG -2012
        #define JAVAN_CLASS_EXACT_PRIMITIVE_FLOAT -2013
        #define JAVAN_CLASS_EXACT_PRIMITIVE_DOUBLE -2014
        #define JAVAN_CLASS_EXACT_PRIMITIVE_VOID -2015
        #define JAVAN_CLASS_EXACT_NUMBER -2016

        typedef struct javan_process_result {
            int exit_code;
            char* stdout_value;
            char* stderr_value;
        } javan_process_result;

        typedef struct javan_root_frame {
            void*** roots;
            int count;
            struct javan_root_frame* next;
        } javan_root_frame;

        struct javan_object_handle {
            void* value;
            unsigned long references;
            struct javan_object_handle* next;
        };

        #define JAVAN_ROOT_FRAME_CACHE_LIMIT 32
        #ifndef JAVAN_ADAPTIVE_GC_MIN_BYTES
        #define JAVAN_ADAPTIVE_GC_MIN_BYTES 134217728UL
        #endif
        #ifndef JAVAN_ADAPTIVE_GC_MIN_ALLOCATIONS
        #define JAVAN_ADAPTIVE_GC_MIN_ALLOCATIONS 1048576UL
        #endif

        typedef void (*javan_native_resource_cleanup)(void* value);

        typedef struct javan_native_resource_frame {
            void* resource;
            javan_native_resource_cleanup cleanup;
            struct javan_native_resource_frame* next;
        } javan_native_resource_frame;

        typedef struct javan_thread javan_thread;

        #define JAVAN_ALLOCATION_CACHE_SIZE 4
        typedef struct {
            void** values;
            javan_allocation_node** nodes;
            int length;
            int capacity;
        } javan_allocation_registry;

        typedef struct {
            javan_runtime_class_state** names;
            javan_runtime_class_state** pointers;
            void* storage;
            int length;
            int capacity;
        } javan_runtime_class_registry;

        static javan_allocation_node* javan_allocations = NULL;
        static javan_runtime_class_registry javan_runtime_classes = { NULL, NULL, NULL, 0, 0 };
        static JavanObjectHandle* javan_object_handles = NULL;
        static void* javan_allocation_cache_values[JAVAN_ALLOCATION_CACHE_SIZE];
        static javan_allocation_node* javan_allocation_cache_nodes[JAVAN_ALLOCATION_CACHE_SIZE];
        static javan_allocation_registry javan_allocation_index = { NULL, NULL, 0, 0 };
        static int javan_allocator_cleanup_registered = 0;
        static int javan_allocator_cleaning = 0;
        static unsigned long javan_total_allocations_value = 0;
        static unsigned long javan_live_allocations_value = 0;
        static unsigned long javan_total_allocated_bytes_value = 0;
        static unsigned long javan_live_allocated_bytes_value = 0;
        static unsigned long javan_peak_live_allocated_bytes_value = 0;
        static unsigned long javan_adaptive_gc_next_bytes = JAVAN_ADAPTIVE_GC_MIN_BYTES;
        static unsigned long javan_adaptive_gc_next_allocations = JAVAN_ADAPTIVE_GC_MIN_ALLOCATIONS;
        static JavanTypeDescriptor* javan_type_descriptors_value = NULL;
        static int javan_type_descriptor_count_value = 0;
        typedef int (*javan_type_assignability_fn)(int, int);
        static _Atomic(javan_type_assignability_fn) javan_type_assignability = NULL;
        static int (*javan_record_object_equals_resolver_value)(void*, void*) = NULL;
        static int (*javan_record_object_hash_code_resolver_value)(void*) = NULL;
        static int (*javan_record_exact_type_resolver_value)(void*, int) = NULL;
        static void* javan_locale_english_value = NULL;
        static void* javan_locale_root_value = NULL;
        static void* javan_charset_utf8_value = NULL;
        static void*** javan_static_roots_value = NULL;
        static int javan_static_root_count_value = 0;
        static JAVAN_THREAD_LOCAL javan_root_frame* javan_root_frames_value = NULL;
        static JAVAN_THREAD_LOCAL javan_root_frame* javan_root_frame_cache_value = NULL;
        static JAVAN_THREAD_LOCAL javan_native_resource_frame* javan_native_resource_frames_value = NULL;
        static JAVAN_THREAD_LOCAL JavanPanicScope* javan_panic_scope_top = NULL;
        static JAVAN_THREAD_LOCAL int javan_root_frame_depth_value = 0;
        static JAVAN_THREAD_LOCAL int javan_frame_root_count_value = 0;
        static JAVAN_THREAD_LOCAL int javan_root_frame_cache_count_value = 0;
        static int javan_heap_stress_initialized = 0;
        static unsigned long javan_heap_stress_interval = 0;
        static unsigned long javan_heap_stress_ticks = 0;
        static int javan_allocation_limit_initialized = 0;
        static unsigned long javan_max_allocation_bytes = 0;
        static unsigned long javan_heap_limit_bytes = 0;
        static int javan_gc_enabled_value = 0;
        static int javan_gc_collecting = 0;
        static javan_allocation_node** javan_gc_mark_worklist = NULL;
        static int javan_gc_mark_worklist_length = 0;
        static int javan_gc_mark_worklist_capacity = 0;
        static int javan_gc_safe_point_initialized = 0;
        static unsigned long javan_gc_safe_point_interval = 0;
        static unsigned long javan_gc_safe_point_ticks = 0;
        static unsigned long javan_gc_collection_count_value = 0;
        static unsigned long javan_gc_collected_allocations_value = 0;
        static unsigned long javan_gc_collected_bytes_value = 0;
        static void** javan_thread_roots_value = NULL;
        static javan_root_frame*** javan_thread_root_frame_heads_value = NULL;
        static int javan_thread_root_count_value = 0;
        static int javan_thread_root_capacity_value = 0;
        static JAVAN_THREAD_LOCAL void* javan_current_thread_value = NULL;
        static JAVAN_THREAD_LOCAL int javan_thread_identity_marker = 0;
        static JAVAN_THREAD_LOCAL const char* javan_utf16_cursor_cache_value = NULL;
        static JAVAN_THREAD_LOCAL const unsigned char* javan_utf16_cursor_cache_position = NULL;
        static JAVAN_THREAD_LOCAL int javan_utf16_cursor_cache_index = 0;
        static JAVAN_THREAD_LOCAL int javan_utf16_cursor_cache_pending_low_surrogate = -1;
        static int javan_runtime_profile_registered = 0;
        static unsigned long javan_profile_platform_thread_objects_created_value = 0;
        static unsigned long javan_profile_virtual_thread_objects_created_value = 0;
        static unsigned long javan_profile_thread_start_calls_value = 0;
        static unsigned long javan_profile_thread_completion_count_value = 0;
        static unsigned long javan_profile_thread_join_calls_value = 0;
        static unsigned long javan_profile_thread_join_interruptions_value = 0;
        static unsigned long javan_profile_thread_interrupt_calls_value = 0;
        static unsigned long javan_profile_thread_park_calls_value = 0;
        static unsigned long javan_profile_thread_park_nanos_calls_value = 0;
        static unsigned long javan_profile_thread_park_until_calls_value = 0;
        static unsigned long javan_profile_thread_unpark_calls_value = 0;
        static unsigned long javan_profile_thread_local_get_calls_value = 0;
        static unsigned long javan_profile_thread_local_set_calls_value = 0;
        static unsigned long javan_profile_thread_local_remove_calls_value = 0;
        static unsigned long javan_profile_executor_execute_calls_value = 0;
        static const char* javan_runtime_profile_json_path_value = NULL;
        static const char* javan_runtime_profile_md_path_value = NULL;
        #if defined(_WIN32)
        static CRITICAL_SECTION javan_runtime_lock_value;
        static INIT_ONCE javan_runtime_lock_once = INIT_ONCE_STATIC_INIT;
        static JAVAN_THREAD_LOCAL int javan_runtime_lock_depth_value = 0;

        static BOOL CALLBACK javan_runtime_lock_initialize_once(
            PINIT_ONCE once,
            PVOID parameter,
            PVOID* context
        ) {
            (void) once;
            (void) parameter;
            (void) context;
            InitializeCriticalSection(&javan_runtime_lock_value);
            return TRUE;
        }

        static int javan_runtime_lock_ensure_initialized(void) {
            return InitOnceExecuteOnce(
                &javan_runtime_lock_once,
                javan_runtime_lock_initialize_once,
                NULL,
                NULL
            ) != 0;
        }

        void javan_runtime_lock_enter(void) {
            if (javan_runtime_lock_ensure_initialized() == 0) {
                javan_panic("unable to initialize runtime lock");
            }
            EnterCriticalSection(&javan_runtime_lock_value);
            javan_runtime_lock_depth_value++;
        }

        void javan_runtime_lock_leave(void) {
            if (javan_runtime_lock_depth_value <= 0) {
                javan_panic("runtime lock underflow");
            }
            javan_runtime_lock_depth_value--;
            LeaveCriticalSection(&javan_runtime_lock_value);
        }

        static void javan_runtime_lock_reset_for_panic(void) {
            if (javan_runtime_lock_ensure_initialized() == 0) {
                return;
            }
            while (javan_runtime_lock_depth_value > 0) {
                javan_runtime_lock_depth_value--;
                LeaveCriticalSection(&javan_runtime_lock_value);
            }
        }
        #else
        static pthread_mutex_t javan_runtime_lock_value;
        static pthread_once_t javan_runtime_lock_once = PTHREAD_ONCE_INIT;
        static JAVAN_THREAD_LOCAL int javan_runtime_lock_depth_value = 0;

        static void javan_runtime_lock_initialize(void) {
            pthread_mutexattr_t attributes;
            if (pthread_mutexattr_init(&attributes) != 0) {
                javan_panic("unable to initialize runtime lock");
            }
            if (pthread_mutexattr_settype(&attributes, PTHREAD_MUTEX_RECURSIVE) != 0) {
                pthread_mutexattr_destroy(&attributes);
                javan_panic("unable to initialize runtime lock");
            }
            if (pthread_mutex_init(&javan_runtime_lock_value, &attributes) != 0) {
                pthread_mutexattr_destroy(&attributes);
                javan_panic("unable to initialize runtime lock");
            }
            pthread_mutexattr_destroy(&attributes);
        }

        void javan_runtime_lock_enter(void) {
            if (pthread_once(&javan_runtime_lock_once, javan_runtime_lock_initialize) != 0) {
                javan_panic("unable to initialize runtime lock");
            }
            if (pthread_mutex_lock(&javan_runtime_lock_value) != 0) {
                javan_panic("unable to acquire runtime lock");
            }
            javan_runtime_lock_depth_value++;
        }

        void javan_runtime_lock_leave(void) {
            if (javan_runtime_lock_depth_value <= 0) {
                javan_panic("runtime lock underflow");
            }
            javan_runtime_lock_depth_value--;
            if (pthread_mutex_unlock(&javan_runtime_lock_value) != 0) {
                javan_panic("unable to release runtime lock");
            }
        }

        static void javan_runtime_lock_reset_for_panic(void) {
            if (pthread_once(&javan_runtime_lock_once, javan_runtime_lock_initialize) != 0) {
                return;
            }
            while (javan_runtime_lock_depth_value > 0) {
                javan_runtime_lock_depth_value--;
                (void) pthread_mutex_unlock(&javan_runtime_lock_value);
            }
        }
        #endif

        int javan_class_initialization_enter(int* state, void** owner, const char* class_name) {
            void* current = (void*) &javan_thread_identity_marker;
            for (;;) {
                javan_runtime_lock_enter();
                if (*state == 2 || (*state == 1 && *owner == current)) {
                    javan_runtime_lock_leave();
                    return 0;
                }
                if (*state == 0) {
                    *state = 1;
                    *owner = current;
                    javan_runtime_lock_leave();
                    return 1;
                }
                if (*state == 3) {
                    javan_runtime_lock_leave();
                    javan_pending_throw("java/lang/NoClassDefFoundError", NULL,
                        class_name, "<clinit>", NULL, -1, -1, NULL);
                    return 0;
                }
                javan_runtime_lock_leave();
                javan_thread_yield();
            }
        }

        void javan_class_initialization_complete(int* state, void** owner, int succeeded) {
            javan_runtime_lock_enter();
            *owner = NULL;
            *state = succeeded ? 2 : 3;
            javan_runtime_lock_leave();
        }

        static void javan_account_allocation(unsigned long size) {
            if (javan_total_allocations_value < ULONG_MAX) {
                javan_total_allocations_value++;
            }
            javan_live_allocations_value++;
            javan_total_allocated_bytes_value = size > ULONG_MAX - javan_total_allocated_bytes_value
                ? ULONG_MAX
                : javan_total_allocated_bytes_value + size;
            javan_live_allocated_bytes_value += size;
            if (javan_live_allocated_bytes_value > javan_peak_live_allocated_bytes_value) {
                javan_peak_live_allocated_bytes_value = javan_live_allocated_bytes_value;
            }
        }

        static void javan_account_free(unsigned long size) {
            if (javan_live_allocations_value == 0 || javan_live_allocated_bytes_value < size) {
                javan_panic("heap accounting underflow");
            }
            javan_live_allocations_value--;
            javan_live_allocated_bytes_value -= size;
        }

        static void javan_account_realloc(unsigned long old_size, unsigned long new_size) {
            if (javan_live_allocated_bytes_value < old_size) {
                javan_panic("heap accounting underflow");
            }
            javan_live_allocated_bytes_value = javan_live_allocated_bytes_value - old_size + new_size;
            if (new_size > old_size) {
                unsigned long growth = new_size - old_size;
                javan_total_allocated_bytes_value = growth > ULONG_MAX - javan_total_allocated_bytes_value
                    ? ULONG_MAX
                    : javan_total_allocated_bytes_value + growth;
            }
            if (javan_live_allocated_bytes_value > javan_peak_live_allocated_bytes_value) {
                javan_peak_live_allocated_bytes_value = javan_live_allocated_bytes_value;
            }
        }

        static void javan_heap_maybe_validate(void);
        static void javan_object_registry_cleanup(void);
        static void javan_object_handle_cleanup_all(void);
        static void javan_runtime_class_registry_cleanup(void);
        static int javan_runtime_class_registry_contains(void* value);
        static void javan_runtime_class_registry_validate_unlocked(void);
        static void javan_gc_mark_object_handles(void);
        static int javan_registered_type_id(void* value);
        typedef int (*javan_enum_ordinal_resolver_fn)(int, void*);
        static _Atomic(javan_enum_ordinal_resolver_fn) javan_enum_ordinal_resolver = NULL;
        typedef int (*javan_collection_equals_fn)(void*, void*);
        typedef javan_collection_equals_fn (*javan_collection_equals_resolver_fn)(void*);
        static _Atomic(javan_collection_equals_resolver_fn) javan_collection_equals_resolver = NULL;
        typedef int (*javan_map_record_hash_fn)(void*);
        typedef javan_map_record_hash_fn (*javan_map_record_hash_resolver_fn)(void*);
        static _Atomic(javan_collection_equals_resolver_fn) javan_map_record_equals_resolver = NULL;
        static _Atomic(javan_map_record_hash_resolver_fn) javan_map_record_hash_resolver = NULL;
        static _Atomic(javan_collection_equals_resolver_fn) javan_map_custom_equals_resolver = NULL;
        static _Atomic(javan_map_record_hash_resolver_fn) javan_map_custom_hash_resolver = NULL;
        static int javan_application_enum_type_id(void* value) {
            if (value == NULL) {
                return 0;
            }
            javan_enum_ordinal_resolver_fn resolver = atomic_load_explicit(&javan_enum_ordinal_resolver, memory_order_acquire);
            if (resolver == NULL) {
                return 0;
            }
            javan_runtime_lock_enter();
            const int type_id = resolver(0, value);
            javan_runtime_lock_leave();
            return type_id > 0 ? type_id : 0;
        }
        static JavanTypeDescriptor* javan_type_descriptor_for(int type_id);
        static int javan_probably_string_key(void* value);
        static javan_materialized_lambda_state* javan_materialized_lambda_state_node_unlocked(void* value);
        static javan_materialized_lambda_state* javan_materialized_lambda_wrapper_state_unlocked(void* value);
        static int javan_materialized_lambda_is_instance_unlocked(void* value);

        static void javan_native_file_cleanup(void* value) {
            if (value != NULL) {
                (void) fclose((FILE*) value);
            }
        }

        static void javan_native_dir_cleanup(void* value) {
            if (value != NULL) {
                (void) closedir((DIR*) value);
            }
        }

        static void javan_native_memory_cleanup(void* value) {
            free(value);
        }

        static void javan_native_resource_push(
            javan_native_resource_frame* frame,
            void* resource,
            javan_native_resource_cleanup cleanup
        ) {
            if (frame == NULL || resource == NULL || cleanup == NULL) {
                javan_panic("invalid native resource frame");
            }
            frame->resource = resource;
            frame->cleanup = cleanup;
            frame->next = javan_native_resource_frames_value;
            javan_native_resource_frames_value = frame;
        }

        static void javan_native_resource_pop(javan_native_resource_frame* frame) {
            if (frame == NULL || javan_native_resource_frames_value != frame) {
                javan_panic("native resource frame mismatch");
            }
            javan_native_resource_frames_value = frame->next;
            frame->resource = NULL;
            frame->cleanup = NULL;
            frame->next = NULL;
        }

        static void javan_native_resource_cleanup_all(void) {
            javan_native_resource_frame* frame = javan_native_resource_frames_value;
            javan_native_resource_frames_value = NULL;
            while (frame != NULL) {
                javan_native_resource_frame* next = frame->next;
                void* resource = frame->resource;
                javan_native_resource_cleanup cleanup = frame->cleanup;
                frame->resource = NULL;
                frame->cleanup = NULL;
                frame->next = NULL;
                if (resource != NULL && cleanup != NULL) {
                    cleanup(resource);
                }
                frame = next;
            }
        }

        static void javan_native_resource_cleanup_to(javan_native_resource_frame* frame_limit) {
            while (javan_native_resource_frames_value != frame_limit && javan_native_resource_frames_value != NULL) {
                javan_native_resource_frame* frame = javan_native_resource_frames_value;
                javan_native_resource_frames_value = frame->next;
                void* resource = frame->resource;
                javan_native_resource_cleanup cleanup = frame->cleanup;
                frame->resource = NULL;
                frame->cleanup = NULL;
                frame->next = NULL;
                if (resource != NULL && cleanup != NULL) {
                    cleanup(resource);
                }
            }
        }

        static javan_root_frame* javan_root_frame_take(void) {
            javan_root_frame* frame = javan_root_frame_cache_value;
            if (frame != NULL) {
                javan_root_frame_cache_value = frame->next;
                frame->next = NULL;
                javan_root_frame_cache_count_value--;
                return frame;
            }
            return (javan_root_frame*) malloc(sizeof(javan_root_frame));
        }

        static void javan_root_frame_release(javan_root_frame* frame) {
            if (frame == NULL) {
                return;
            }
            if (javan_root_frame_cache_count_value < JAVAN_ROOT_FRAME_CACHE_LIMIT) {
                frame->roots = NULL;
                frame->count = 0;
                frame->next = javan_root_frame_cache_value;
                javan_root_frame_cache_value = frame;
                javan_root_frame_cache_count_value++;
                return;
            }
            free(frame);
        }

        static void javan_root_frame_cache_cleanup(void) {
            javan_root_frame* frame = javan_root_frame_cache_value;
            while (frame != NULL) {
                javan_root_frame* next = frame->next;
                free(frame);
                frame = next;
            }
            javan_root_frame_cache_value = NULL;
            javan_root_frame_cache_count_value = 0;
        }

        static void javan_root_frame_cleanup(void) {
            javan_runtime_lock_enter();
            javan_root_frame* frame = javan_root_frames_value;
            while (frame != NULL) {
                javan_root_frame* next = frame->next;
                javan_root_frame_release(frame);
                frame = next;
            }
            javan_root_frames_value = NULL;
            javan_root_frame_depth_value = 0;
            javan_frame_root_count_value = 0;
            javan_runtime_lock_leave();
        }

        static void javan_root_frame_cleanup_to(
            javan_root_frame* frame_limit,
            int depth,
            int root_count
        ) {
            javan_runtime_lock_enter();
            while (javan_root_frames_value != frame_limit && javan_root_frames_value != NULL) {
                javan_root_frame* frame = javan_root_frames_value;
                javan_root_frames_value = frame->next;
                javan_root_frame_release(frame);
            }
            javan_root_frame_depth_value = depth;
            javan_frame_root_count_value = root_count;
            javan_runtime_lock_leave();
        }

        void javan_panic_scope_push(JavanPanicScope* scope, jmp_buf* target) {
            if (scope == NULL || target == NULL) {
                javan_panic("invalid panic scope");
            }
            scope->target = target;
            scope->previous_target = javan_panic_target;
            scope->source_context_top = javan_source_context_top;
            scope->root_frame_head = (void*) javan_root_frames_value;
            scope->root_frame_depth = javan_root_frame_depth_value;
            scope->frame_root_count = javan_frame_root_count_value;
            scope->native_resource_frame_head = (void*) javan_native_resource_frames_value;
            scope->previous = javan_panic_scope_top;
            javan_panic_scope_top = scope;
            javan_panic_target = target;
            javan_clear_error();
        }

        void javan_panic_scope_pop(JavanPanicScope* scope) {
            if (scope == NULL || javan_panic_scope_top != scope) {
                javan_panic("panic scope mismatch");
            }
            javan_panic_scope_top = scope->previous;
            javan_panic_target = scope->previous_target;
            scope->target = NULL;
            scope->previous_target = NULL;
            scope->source_context_top = NULL;
            scope->root_frame_head = NULL;
            scope->root_frame_depth = 0;
            scope->frame_root_count = 0;
            scope->native_resource_frame_head = NULL;
            scope->previous = NULL;
        }

        static int javan_panic_scope_recover_current(jmp_buf* target) {
            JavanPanicScope* scope = javan_panic_scope_top;
            if (scope == NULL || scope->target != target) {
                return 0;
            }
            javan_native_resource_cleanup_to((javan_native_resource_frame*) scope->native_resource_frame_head);
            javan_root_frame_cleanup_to(
                (javan_root_frame*) scope->root_frame_head,
                scope->root_frame_depth,
                scope->frame_root_count
            );
            javan_source_context_top = scope->source_context_top;
            javan_panic_scope_top = scope->previous;
            javan_panic_target = scope->previous_target;
            scope->target = NULL;
            scope->previous_target = NULL;
            scope->source_context_top = NULL;
            scope->root_frame_head = NULL;
            scope->root_frame_depth = 0;
            scope->frame_root_count = 0;
            scope->native_resource_frame_head = NULL;
            scope->previous = NULL;
            return 1;
        }

        static void javan_thread_root_cleanup(void) {
            free(javan_thread_roots_value);
            javan_thread_roots_value = NULL;
            free(javan_thread_root_frame_heads_value);
            javan_thread_root_frame_heads_value = NULL;
            javan_thread_root_count_value = 0;
            javan_thread_root_capacity_value = 0;
        }

        static void javan_allocator_cleanup(void) {
            javan_allocator_cleaning = 1;
            javan_native_resource_cleanup_all();
            javan_root_frame_cleanup();
            javan_root_frame_cache_cleanup();
            javan_thread_root_cleanup();
            javan_object_handle_cleanup_all();
            javan_object_registry_cleanup();
            javan_runtime_class_registry_cleanup();
            for (int index = 0; index < JAVAN_ALLOCATION_CACHE_SIZE; index++) {
                javan_allocation_cache_values[index] = NULL;
                javan_allocation_cache_nodes[index] = NULL;
            }
            free(javan_allocation_index.values);
            free(javan_allocation_index.nodes);
            javan_allocation_index.values = NULL;
            javan_allocation_index.nodes = NULL;
            javan_allocation_index.length = 0;
            javan_allocation_index.capacity = 0;
            free(javan_gc_mark_worklist);
            javan_gc_mark_worklist = NULL;
            javan_gc_mark_worklist_length = 0;
            javan_gc_mark_worklist_capacity = 0;
            javan_allocation_node* node = javan_allocations;
            javan_allocations = NULL;
            while (node != NULL) {
                javan_allocation_node* next = node->next;
                free(node->base);
                free(node);
                node = next;
            }
            javan_live_allocations_value = 0;
            javan_live_allocated_bytes_value = 0;
            javan_adaptive_gc_next_bytes = JAVAN_ADAPTIVE_GC_MIN_BYTES;
            javan_adaptive_gc_next_allocations = JAVAN_ADAPTIVE_GC_MIN_ALLOCATIONS;
            javan_allocator_cleaning = 0;
        }

        static int javan_runtime_profile_requested(void) {
            const char* json_path = javan_runtime_profile_json_path_value;
            const char* markdown_path = javan_runtime_profile_md_path_value;
            return (json_path != NULL && json_path[0] != '\\0')
                || (markdown_path != NULL && markdown_path[0] != '\\0');
        }

        void javan_runtime_profile_consume_args(int* argc, char*** argv) {
            if (argc == NULL || argv == NULL || *argv == NULL) {
                return;
            }
            char** values = *argv;
            int input_count = *argc;
            int out = input_count > 0 ? 1 : 0;
            for (int index = 1; index < input_count; index++) {
                const char* argument = values[index];
                if (argument != NULL && strncmp(argument, "--javan-runtime-profile-json=", 29) == 0) {
                    javan_runtime_profile_json_path_value = argument + 29;
                    continue;
                }
                if (argument != NULL && strncmp(argument, "--javan-runtime-profile-md=", 27) == 0) {
                    javan_runtime_profile_md_path_value = argument + 27;
                    continue;
                }
                values[out] = values[index];
                out++;
            }
            if (out < input_count) {
                values[out] = NULL;
            }
            *argc = out;
        }

        static void javan_runtime_profile_write(void) {
            const char* json_path = javan_runtime_profile_json_path_value;
            const char* markdown_path = javan_runtime_profile_md_path_value;
            if ((json_path == NULL || json_path[0] == '\\0')
                && (markdown_path == NULL || markdown_path[0] == '\\0')) {
                return;
            }
            javan_runtime_lock_enter();
            unsigned long platform_thread_objects_created = javan_profile_platform_thread_objects_created_value;
            unsigned long virtual_thread_objects_created = javan_profile_virtual_thread_objects_created_value;
            unsigned long thread_start_calls = javan_profile_thread_start_calls_value;
            unsigned long thread_completion_count = javan_profile_thread_completion_count_value;
            unsigned long thread_join_calls = javan_profile_thread_join_calls_value;
            unsigned long thread_join_interruptions = javan_profile_thread_join_interruptions_value;
            unsigned long thread_interrupt_calls = javan_profile_thread_interrupt_calls_value;
            unsigned long thread_park_calls = javan_profile_thread_park_calls_value;
            unsigned long thread_park_nanos_calls = javan_profile_thread_park_nanos_calls_value;
            unsigned long thread_park_until_calls = javan_profile_thread_park_until_calls_value;
            unsigned long thread_unpark_calls = javan_profile_thread_unpark_calls_value;
            unsigned long thread_local_get_calls = javan_profile_thread_local_get_calls_value;
            unsigned long thread_local_set_calls = javan_profile_thread_local_set_calls_value;
            unsigned long thread_local_remove_calls = javan_profile_thread_local_remove_calls_value;
            unsigned long executor_execute_calls = javan_profile_executor_execute_calls_value;
            unsigned long registered_thread_roots = (unsigned long) javan_thread_root_count_value;
            int current_thread_root_present = 0;
            if (javan_current_thread_value != NULL) {
                for (int index = 0; index < javan_thread_root_count_value; index++) {
                    if (javan_thread_roots_value[index] == javan_current_thread_value) {
                        current_thread_root_present = 1;
                        break;
                    }
                }
            }
            unsigned long active_worker_thread_roots = registered_thread_roots;
            if (current_thread_root_present != 0 && active_worker_thread_roots > 0) {
                active_worker_thread_roots--;
            }
            javan_runtime_lock_leave();
            if (json_path != NULL && json_path[0] != '\\0') {
                FILE* json = javan_file_open(json_path, "w");
                if (json != NULL) {
                    fprintf(json, "{\\n");
                    fprintf(json, "  \\"schemaVersion\\": 1,\\n");
                    fprintf(json, "  \\"status\\": \\"collected\\",\\n");
                    fprintf(json, "  \\"requested\\": true,\\n");
                    fprintf(json, "  \\"enabled\\": true,\\n");
                    fprintf(json, "  \\"collectionState\\": \\"collected\\",\\n");
                    fprintf(json, "  \\"reason\\": \\"Runtime profiling counters were collected during native execution.\\",\\n");
                    fprintf(json, "  \\"disabledProfilingModules\\": [],\\n");
                    fprintf(json, "  \\"platformThreadObjectsCreated\\": %lu,\\n", platform_thread_objects_created);
                    fprintf(json, "  \\"virtualThreadObjectsCreated\\": %lu,\\n", virtual_thread_objects_created);
                    fprintf(json, "  \\"threadStartCalls\\": %lu,\\n", thread_start_calls);
                    fprintf(json, "  \\"threadCompletions\\": %lu,\\n", thread_completion_count);
                    fprintf(json, "  \\"threadJoinCalls\\": %lu,\\n", thread_join_calls);
                    fprintf(json, "  \\"threadJoinInterruptions\\": %lu,\\n", thread_join_interruptions);
                    fprintf(json, "  \\"threadInterruptCalls\\": %lu,\\n", thread_interrupt_calls);
                    fprintf(json, "  \\"threadParkCalls\\": %lu,\\n", thread_park_calls);
                    fprintf(json, "  \\"threadParkNanosCalls\\": %lu,\\n", thread_park_nanos_calls);
                    fprintf(json, "  \\"threadParkUntilCalls\\": %lu,\\n", thread_park_until_calls);
                    fprintf(json, "  \\"threadUnparkCalls\\": %lu,\\n", thread_unpark_calls);
                    fprintf(json, "  \\"threadLocalGetCalls\\": %lu,\\n", thread_local_get_calls);
                    fprintf(json, "  \\"threadLocalSetCalls\\": %lu,\\n", thread_local_set_calls);
                    fprintf(json, "  \\"threadLocalRemoveCalls\\": %lu,\\n", thread_local_remove_calls);
                    fprintf(json, "  \\"executorExecuteCalls\\": %lu,\\n", executor_execute_calls);
                    fprintf(json, "  \\"registeredThreadRoots\\": %lu,\\n", registered_thread_roots);
                    fprintf(json, "  \\"activeWorkerThreadRoots\\": %lu,\\n", active_worker_thread_roots);
                    fprintf(json, "  \\"currentThreadRootPresent\\": %s\\n", current_thread_root_present != 0 ? "true" : "false");
                    fprintf(json, "}\\n");
                    fclose(json);
                }
            }
            if (markdown_path != NULL && markdown_path[0] != '\\0') {
                FILE* markdown = javan_file_open(markdown_path, "w");
                if (markdown != NULL) {
                    fprintf(markdown, "# Runtime Profiling\\n\\n");
                    fprintf(markdown, "- status: `collected`\\n");
                    fprintf(markdown, "- requested: `true`\\n");
                    fprintf(markdown, "- enabled: `true`\\n");
                    fprintf(markdown, "- collectionState: `collected`\\n");
                    fprintf(markdown, "- disabledProfilingModules: `-`\\n");
                    fprintf(markdown, "- reason: Runtime profiling counters were collected during native execution.\\n");
                    fprintf(markdown, "- platformThreadObjectsCreated: `%lu`\\n", platform_thread_objects_created);
                    fprintf(markdown, "- virtualThreadObjectsCreated: `%lu`\\n", virtual_thread_objects_created);
                    fprintf(markdown, "- threadStartCalls: `%lu`\\n", thread_start_calls);
                    fprintf(markdown, "- threadCompletions: `%lu`\\n", thread_completion_count);
                    fprintf(markdown, "- threadJoinCalls: `%lu`\\n", thread_join_calls);
                    fprintf(markdown, "- threadJoinInterruptions: `%lu`\\n", thread_join_interruptions);
                    fprintf(markdown, "- threadInterruptCalls: `%lu`\\n", thread_interrupt_calls);
                    fprintf(markdown, "- threadParkCalls: `%lu`\\n", thread_park_calls);
                    fprintf(markdown, "- threadParkNanosCalls: `%lu`\\n", thread_park_nanos_calls);
                    fprintf(markdown, "- threadParkUntilCalls: `%lu`\\n", thread_park_until_calls);
                    fprintf(markdown, "- threadUnparkCalls: `%lu`\\n", thread_unpark_calls);
                    fprintf(markdown, "- threadLocalGetCalls: `%lu`\\n", thread_local_get_calls);
                    fprintf(markdown, "- threadLocalSetCalls: `%lu`\\n", thread_local_set_calls);
                    fprintf(markdown, "- threadLocalRemoveCalls: `%lu`\\n", thread_local_remove_calls);
                    fprintf(markdown, "- executorExecuteCalls: `%lu`\\n", executor_execute_calls);
                    fprintf(markdown, "- registeredThreadRoots: `%lu`\\n", registered_thread_roots);
                    fprintf(markdown, "- activeWorkerThreadRoots: `%lu`\\n", active_worker_thread_roots);
                    fprintf(markdown, "- currentThreadRootPresent: `%s`\\n", current_thread_root_present != 0 ? "true" : "false");
                    fclose(markdown);
                }
            }
        }

        """;

    private static final String SOURCE_HEAP_TAIL_A = """
        static void javan_allocator_ensure_cleanup(void) {
            if (javan_allocator_cleanup_registered == 0) {
                if (atexit(javan_allocator_cleanup) != 0) {
                    javan_panic("unable to register allocator cleanup");
                }
                javan_allocator_cleanup_registered = 1;
            }
            if (javan_runtime_profile_registered == 0 && javan_runtime_profile_requested() != 0) {
                if (atexit(javan_runtime_profile_write) != 0) {
                    javan_panic("unable to register runtime profiling cleanup");
                }
                javan_runtime_profile_registered = 1;
            }
        }

        static void javan_allocation_cache_remove(void* value) {
            if (value == NULL) {
                return;
            }
            for (int index = 0; index < JAVAN_ALLOCATION_CACHE_SIZE; index++) {
                if (javan_allocation_cache_values[index] == value) {
                    javan_allocation_cache_values[index] = NULL;
                    javan_allocation_cache_nodes[index] = NULL;
                }
            }
        }

        static void javan_allocation_cache_store(void* value, javan_allocation_node* node) {
            if (value == NULL || node == NULL) {
                return;
            }
            javan_allocation_cache_remove(value);
            for (int index = JAVAN_ALLOCATION_CACHE_SIZE - 1; index > 0; index--) {
                javan_allocation_cache_values[index] = javan_allocation_cache_values[index - 1];
                javan_allocation_cache_nodes[index] = javan_allocation_cache_nodes[index - 1];
            }
            javan_allocation_cache_values[0] = value;
            javan_allocation_cache_nodes[0] = node;
        }

        static javan_allocation_node* javan_allocation_cache_lookup(void* value) {
            if (value == NULL) {
                return NULL;
            }
            for (int index = 0; index < JAVAN_ALLOCATION_CACHE_SIZE; index++) {
                if (javan_allocation_cache_values[index] == value) {
                    javan_allocation_node* node = javan_allocation_cache_nodes[index];
                    if (index > 0 && node != NULL) {
                        for (int shift = index; shift > 0; shift--) {
                            javan_allocation_cache_values[shift] = javan_allocation_cache_values[shift - 1];
                            javan_allocation_cache_nodes[shift] = javan_allocation_cache_nodes[shift - 1];
                        }
                        javan_allocation_cache_values[0] = value;
                        javan_allocation_cache_nodes[0] = node;
                    }
                    return node;
                }
            }
            return NULL;
        }

        static int javan_allocation_registry_ensure_capacity(int required);
        static void javan_allocation_registry_put(void* value, javan_allocation_node* node);
        static void javan_allocation_registry_remove(void* value);
        static javan_allocation_node* javan_allocation_registry_lookup(void* value);

        static void javan_track_allocation(
            void* value,
            void* base,
            unsigned long size,
            int kind,
            int type_id,
            int runtime_kind
        ) {
            javan_runtime_lock_enter();
            javan_allocator_ensure_cleanup();
            javan_allocation_node* node = (javan_allocation_node*) malloc(sizeof(javan_allocation_node));
            if (node == NULL) {
                javan_gc_collect();
                node = (javan_allocation_node*) malloc(sizeof(javan_allocation_node));
                if (node == NULL) {
                    javan_runtime_lock_leave();
                    free(base);
                    javan_panic("out of memory");
                }
            }
            if (javan_allocation_index.length == INT_MAX
                || javan_allocation_registry_ensure_capacity(javan_allocation_index.length + 1) == 0) {
                javan_runtime_lock_leave();
                free(node);
                free(base);
                javan_panic("out of memory");
            }
            node->value = value;
            node->base = base;
            node->size = size;
            node->kind = kind;
            node->type_id = type_id;
            node->collectible = runtime_kind == JAVAN_RUNTIME_KIND_STRING
                || runtime_kind == JAVAN_RUNTIME_KIND_THROWABLE_STATE
                || runtime_kind == JAVAN_RUNTIME_KIND_CAUGHT_THROWABLE
                || runtime_kind == JAVAN_RUNTIME_KIND_METHOD
                || runtime_kind == JAVAN_RUNTIME_KIND_CONSTRUCTOR
                || runtime_kind == JAVAN_RUNTIME_KIND_FIELD;
            node->runtime_kind = runtime_kind;
            node->mark = 0;
            node->array_class_name = NULL;
            node->next = javan_allocations;
            javan_allocations = node;
            javan_allocation_cache_store(value, node);
            javan_allocation_registry_put(value, node);
            javan_account_allocation(size);
            javan_heap_maybe_validate();
            javan_runtime_lock_leave();
        }

        static javan_allocation_node* javan_find_allocation_locked(void* value, javan_allocation_node** previous) {
            if (javan_runtime_lock_depth_value <= 0) {
                javan_panic("allocation lookup requires runtime lock");
                return NULL;
            }
            if (value == NULL) {
                if (previous != NULL) {
                    *previous = NULL;
                }
                return NULL;
            }
            if (previous == NULL) {
                javan_allocation_node* cached = javan_allocation_cache_lookup(value);
                if (cached != NULL) {
                    return cached;
                }
                javan_allocation_node* indexed = javan_allocation_registry_lookup(value);
                if (indexed != NULL) {
                    javan_allocation_cache_store(value, indexed);
                    return indexed;
                }
                return NULL;
            }
            javan_allocation_node* prior = NULL;
            javan_allocation_node* node = javan_allocations;
            while (node != NULL) {
                if (node->value == value) {
                    if (previous != NULL) {
                        *previous = prior;
                    }
                    javan_allocation_cache_store(value, node);
                    return node;
                }
                prior = node;
                node = node->next;
            }
            if (previous != NULL) {
                *previous = NULL;
            }
            return NULL;
        }

        static int javan_find_allocation(void* value, javan_allocation_metadata* snapshot) {
            if (snapshot == NULL) {
                javan_panic("allocation lookup requires snapshot");
                return 0;
            }
            javan_runtime_lock_enter();
            javan_allocation_node* node = javan_find_allocation_locked(value, NULL);
            int found = node != NULL;
            if (found != 0) {
                snapshot->value = node->value;
                snapshot->base = node->base;
                snapshot->size = node->size;
                snapshot->kind = node->kind;
                snapshot->type_id = node->type_id;
                snapshot->collectible = node->collectible;
                snapshot->runtime_kind = node->runtime_kind;
                snapshot->array_class_name = node->array_class_name;
            } else {
                memset(snapshot, 0, sizeof(javan_allocation_metadata));
            }
            javan_runtime_lock_leave();
            return found;
        }

        void javan_register_type_descriptors(JavanTypeDescriptor* descriptors, int count) {
            javan_runtime_lock_enter();
            if (count < 0) {
                javan_runtime_lock_leave();
                javan_panic("invalid type descriptor count");
            }
            if (count > 0 && descriptors == NULL) {
                javan_runtime_lock_leave();
                javan_panic("invalid type descriptor inventory");
            }
            for (int index = 0; index < count; index++) {
                if (descriptors[index].type_id == 0
                    || descriptors[index].name == NULL
                    || descriptors[index].jvm_name == NULL
                    || descriptors[index].super_name == NULL
                    || descriptors[index].object_field_count < 0) {
                    javan_runtime_lock_leave();
                    javan_panic("invalid type descriptor");
                }
                if (descriptors[index].object_field_count > 0 && descriptors[index].object_field_offsets == NULL) {
                    javan_runtime_lock_leave();
                    javan_panic("invalid type field descriptor");
                }
            }
            javan_type_descriptors_value = descriptors;
            javan_type_descriptor_count_value = count;
            javan_heap_maybe_validate();
            javan_runtime_lock_leave();
        }

        void javan_register_type_assignability(int (*resolver)(int, int)) {
            atomic_store_explicit(&javan_type_assignability, resolver, memory_order_release);
        }

        void javan_register_record_object_method_resolvers(
            int (*equals_resolver)(void*, void*),
            int (*hash_code_resolver)(void*),
            int (*exact_type_resolver)(void*, int)
        ) {
            javan_runtime_lock_enter();
            javan_record_object_equals_resolver_value = equals_resolver;
            javan_record_object_hash_code_resolver_value = hash_code_resolver;
            javan_record_exact_type_resolver_value = exact_type_resolver;
            javan_runtime_lock_leave();
        }

        #define JAVAN_TYPE_JAVA_LANG_INTEGER -1001
        #define JAVAN_TYPE_JAVA_LANG_LONG -1002
        #define JAVAN_TYPE_JAVA_LANG_FLOAT -1003
        #define JAVAN_TYPE_JAVA_LANG_DOUBLE -1004
        #define JAVAN_TYPE_JAVA_LANG_BOOLEAN -1005
        #define JAVAN_TYPE_JAVA_LANG_BYTE -1015
        #define JAVAN_TYPE_JAVA_LANG_SHORT -1016
        #define JAVAN_TYPE_JAVA_LANG_CHARACTER -1014
        #define JAVAN_TYPE_JAVA_NIO_FILE_ATTRIBUTE_FILE_TIME -1006
        #define JAVAN_TYPE_JAVA_TIME_DURATION -1007
        #define JAVAN_TYPE_JAVA_LANG_THREAD -1008
        #define JAVAN_TYPE_JAVA_LANG_THREAD_LOCAL -1009
        #define JAVAN_TYPE_JAVA_LANG_INHERITABLE_THREAD_LOCAL -1017
        #define JAVAN_TYPE_JAVA_NIO_CHARSET_CHARSET -1018
        #define JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_INTEGER -1019
        #define JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_LONG -1020
        #define JAVAN_TYPE_JAVA_TIME_FORMAT_DATE_TIME_FORMATTER -1010
        #define JAVAN_TYPE_JAVA_TIME_FORMAT_DATE_TIME_FORMATTER_BUILDER -1011
        #define JAVAN_TYPE_JAVA_TIME_FORMAT_TEXT_STYLE -1012
        #define JAVAN_TYPE_JAVA_UTIL_LOCALE -1013

        static int javan_array_kind_collectible(int type_id) {
            return type_id == JAVAN_ARRAY_KIND_OBJECT
                || type_id == JAVAN_ARRAY_KIND_INT
                || type_id == JAVAN_ARRAY_KIND_LONG
                || type_id == JAVAN_ARRAY_KIND_FLOAT
                || type_id == JAVAN_ARRAY_KIND_DOUBLE
                || type_id == JAVAN_ARRAY_KIND_BYTE
                || type_id == JAVAN_ARRAY_KIND_BOOLEAN
                || type_id == JAVAN_ARRAY_KIND_SHORT
                || type_id == JAVAN_ARRAY_KIND_CHAR;
        }

        static int javan_object_kind_collectible(int type_id) {
            return type_id > 0
                || type_id == JAVAN_TYPE_JAVA_LANG_INTEGER
                || type_id == JAVAN_TYPE_JAVA_LANG_LONG
                || type_id == JAVAN_TYPE_JAVA_LANG_FLOAT
                || type_id == JAVAN_TYPE_JAVA_LANG_DOUBLE
                || type_id == JAVAN_TYPE_JAVA_LANG_BOOLEAN
                || type_id == JAVAN_TYPE_JAVA_LANG_BYTE
                || type_id == JAVAN_TYPE_JAVA_LANG_SHORT
                || type_id == JAVAN_TYPE_JAVA_LANG_CHARACTER
                || type_id == JAVAN_TYPE_JAVA_NIO_FILE_ATTRIBUTE_FILE_TIME
                || type_id == JAVAN_TYPE_JAVA_TIME_DURATION
                || type_id == JAVAN_TYPE_JAVA_LANG_THREAD
                || type_id == JAVAN_TYPE_JAVA_LANG_THREAD_LOCAL
                || type_id == JAVAN_TYPE_JAVA_LANG_INHERITABLE_THREAD_LOCAL
                || type_id == JAVAN_TYPE_JAVA_TIME_FORMAT_DATE_TIME_FORMATTER
                || type_id == JAVAN_TYPE_JAVA_TIME_FORMAT_DATE_TIME_FORMATTER_BUILDER
                || type_id == JAVAN_TYPE_JAVA_TIME_FORMAT_TEXT_STYLE
                || type_id == JAVAN_TYPE_JAVA_UTIL_LOCALE
                || type_id == JAVAN_TYPE_JAVA_NIO_CHARSET_CHARSET;
        }

        static void javan_update_allocation_metadata(void* value, int kind, int type_id) {
            javan_runtime_lock_enter();
            javan_allocation_node* node = javan_find_allocation_locked(value, NULL);
            if (node == NULL) {
                javan_runtime_lock_leave();
                javan_panic("unknown runtime allocation");
            }
            node->kind = kind;
            node->type_id = type_id;
            node->collectible = ((kind == JAVAN_HEAP_KIND_OBJECT && javan_object_kind_collectible(type_id) != 0)
                || (kind == JAVAN_HEAP_KIND_ARRAY && javan_array_kind_collectible(type_id) != 0)) ? 1 : 0;
            if (kind != JAVAN_HEAP_KIND_ARRAY) {
                node->array_class_name = NULL;
            }
            javan_heap_maybe_validate();
            javan_runtime_lock_leave();
        }

        static void javan_update_array_class_name(void* value, const char* class_name) {
            javan_runtime_lock_enter();
            javan_allocation_node* node = javan_find_allocation_locked(value, NULL);
            if (node == NULL) {
                javan_runtime_lock_leave();
                javan_panic("unknown array allocation");
            }
            if (node->kind != JAVAN_HEAP_KIND_ARRAY) {
                javan_runtime_lock_leave();
                javan_panic("invalid array allocation tag");
            }
            if (class_name == NULL || class_name[0] == '\\0') {
                javan_runtime_lock_leave();
                javan_panic("invalid array class name");
            }
            node->array_class_name = class_name;
            javan_heap_maybe_validate();
            javan_runtime_lock_leave();
        }

        static void javan_update_runtime_allocation_kind(void* value, int runtime_kind) {
            javan_runtime_lock_enter();
            javan_allocation_node* node = javan_find_allocation_locked(value, NULL);
            if (node == NULL) {
                javan_runtime_lock_leave();
                javan_panic("unknown runtime allocation");
            }
            if (node->kind != JAVAN_HEAP_KIND_RUNTIME) {
                javan_runtime_lock_leave();
                javan_panic("invalid runtime allocation tag");
            }
            node->runtime_kind = runtime_kind;
            node->collectible = runtime_kind == JAVAN_RUNTIME_KIND_STRING
                || runtime_kind == JAVAN_RUNTIME_KIND_PROCESS_RESULT
                || runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_LIST
                || runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_ITERATOR
                || runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_MAP
                || runtime_kind == JAVAN_RUNTIME_KIND_MAP_ENTRY
                || runtime_kind == JAVAN_RUNTIME_KIND_OPTIONAL
                || runtime_kind == JAVAN_RUNTIME_KIND_STRING_BUILDER
                || runtime_kind == JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_BUILDER
                || runtime_kind == JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_FACTORY
                || runtime_kind == JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_EXECUTOR
                || runtime_kind == JAVAN_RUNTIME_KIND_CLASS
                || runtime_kind == JAVAN_RUNTIME_KIND_OWNED_BUFFER
                || runtime_kind == JAVAN_RUNTIME_KIND_INET_ADDRESS
                || runtime_kind == JAVAN_RUNTIME_KIND_INET_SOCKET_ADDRESS
                || runtime_kind == JAVAN_RUNTIME_KIND_SOCKET
                || runtime_kind == JAVAN_RUNTIME_KIND_SERVER_SOCKET
                || runtime_kind == JAVAN_RUNTIME_KIND_SOCKET_INPUT_STREAM
                || runtime_kind == JAVAN_RUNTIME_KIND_SOCKET_OUTPUT_STREAM
                || runtime_kind == JAVAN_RUNTIME_KIND_RESOURCE_INPUT_STREAM
                || runtime_kind == JAVAN_RUNTIME_KIND_URI
                || runtime_kind == JAVAN_RUNTIME_KIND_HTTP_CLIENT
                || runtime_kind == JAVAN_RUNTIME_KIND_HTTP_REQUEST_BUILDER
                || runtime_kind == JAVAN_RUNTIME_KIND_HTTP_REQUEST
                || runtime_kind == JAVAN_RUNTIME_KIND_HTTP_BODY_PUBLISHER
                || runtime_kind == JAVAN_RUNTIME_KIND_HTTP_BODY_HANDLER
                || runtime_kind == JAVAN_RUNTIME_KIND_HTTP_RESPONSE
                || runtime_kind == JAVAN_RUNTIME_KIND_HTTP_SERVER
                || runtime_kind == JAVAN_RUNTIME_KIND_HTTP_CONTEXT
                || runtime_kind == JAVAN_RUNTIME_KIND_HTTP_EXCHANGE
                || runtime_kind == JAVAN_RUNTIME_KIND_HTTP_EXCHANGE_OUTPUT_STREAM
                || runtime_kind == JAVAN_RUNTIME_KIND_HTTP_HEADERS
                || runtime_kind == JAVAN_RUNTIME_KIND_HTTP_EXCHANGE_INPUT_STREAM
                || runtime_kind == JAVAN_RUNTIME_KIND_SCHEDULED_THREAD_POOL_EXECUTOR
                || runtime_kind == JAVAN_RUNTIME_KIND_ATOMIC_LONG
                || runtime_kind == JAVAN_RUNTIME_KIND_ATOMIC_BOOLEAN
                || runtime_kind == JAVAN_RUNTIME_KIND_ATOMIC_INTEGER
                || runtime_kind == JAVAN_RUNTIME_KIND_ATOMIC_REFERENCE
                || runtime_kind == JAVAN_RUNTIME_KIND_MATERIALIZED_LAMBDA
                || runtime_kind == JAVAN_RUNTIME_KIND_THROWABLE_STATE
                || runtime_kind == JAVAN_RUNTIME_KIND_CAUGHT_THROWABLE
                || runtime_kind == JAVAN_RUNTIME_KIND_SECURE_RANDOM
                || runtime_kind == JAVAN_RUNTIME_KIND_UUID
                || runtime_kind == JAVAN_RUNTIME_KIND_METHOD
                || runtime_kind == JAVAN_RUNTIME_KIND_CONSTRUCTOR
                || runtime_kind == JAVAN_RUNTIME_KIND_FIELD
                || runtime_kind == JAVAN_RUNTIME_KIND_SERVICE_LOADER
                || runtime_kind == JAVAN_RUNTIME_KIND_SERVICE_ITERATOR;
            javan_heap_maybe_validate();
            javan_runtime_lock_leave();
        }

        void javan_root_frame_push(void*** roots, int count) {
            javan_runtime_lock_enter();
            if (count < 0) {
                javan_runtime_lock_leave();
                javan_panic("invalid root frame count");
            }
            if (count > 0 && roots == NULL) {
                javan_runtime_lock_leave();
                javan_panic("invalid root frame");
            }
            for (int index = 0; index < count; index++) {
                if (roots[index] == NULL) {
                    javan_runtime_lock_leave();
                    javan_panic("invalid root frame slot");
                }
            }
            javan_allocator_ensure_cleanup();
            javan_root_frame* frame = javan_root_frame_take();
            if (frame == NULL) {
                javan_runtime_lock_leave();
                javan_panic("out of memory");
            }
            frame->roots = roots;
            frame->count = count;
            frame->next = javan_root_frames_value;
            javan_root_frames_value = frame;
            javan_root_frame_depth_value++;
            javan_frame_root_count_value += count;
            javan_heap_maybe_validate();
            javan_runtime_lock_leave();
        }

        void javan_root_frame_pop(void*** roots) {
            javan_runtime_lock_enter();
            javan_root_frame* frame = javan_root_frames_value;
            if (frame == NULL) {
                javan_runtime_lock_leave();
                javan_panic("root frame underflow");
            }
            if (frame->roots != roots) {
                javan_runtime_lock_leave();
                javan_panic("root frame pop mismatch");
            }
            javan_root_frames_value = frame->next;
            javan_root_frame_depth_value--;
            javan_frame_root_count_value -= frame->count;
            javan_root_frame_release(frame);
            javan_heap_maybe_validate();
            javan_runtime_lock_leave();
        }

        void javan_register_static_roots(void*** roots, int count) {
            javan_runtime_lock_enter();
            if (count < 0) {
                javan_runtime_lock_leave();
                javan_panic("invalid static root count");
            }
            if (count > 0 && roots == NULL) {
                javan_runtime_lock_leave();
                javan_panic("invalid static root inventory");
            }
            javan_static_roots_value = roots;
            javan_static_root_count_value = count;
            javan_gc_enabled_value = 1;
            javan_heap_maybe_validate();
            javan_runtime_lock_leave();
        }

        unsigned long javan_heap_live_allocations(void) {
            return javan_live_allocations_value;
        }

        unsigned long javan_heap_live_bytes(void) {
            return javan_live_allocated_bytes_value;
        }

        unsigned long javan_heap_total_allocations(void) {
            return javan_total_allocations_value;
        }

        unsigned long javan_heap_total_allocated_bytes(void) {
            return javan_total_allocated_bytes_value;
        }

        unsigned long javan_heap_peak_live_bytes(void) {
            return javan_peak_live_allocated_bytes_value;
        }

        unsigned long javan_heap_gc_collections(void) {
            return javan_gc_collection_count_value;
        }

        unsigned long javan_heap_gc_collected_allocations(void) {
            return javan_gc_collected_allocations_value;
        }

        unsigned long javan_heap_gc_collected_bytes(void) {
            return javan_gc_collected_bytes_value;
        }

        int javan_heap_type_descriptor_count(void) {
            return javan_type_descriptor_count_value;
        }

        int javan_heap_static_root_count(void) {
            return javan_static_root_count_value;
        }

        int javan_heap_root_frame_depth(void) {
            return javan_root_frame_depth_value;
        }

        int javan_heap_frame_root_count(void) {
            return javan_frame_root_count_value;
        }

        static void javan_validate_owned_runtime_buffer_reference(void* value) {
            if (value == NULL) {
                return;
            }
            javan_allocation_node* buffer = javan_find_allocation_locked(value, NULL);
            if (buffer == NULL
                || buffer->kind != JAVAN_HEAP_KIND_RUNTIME
                || buffer->runtime_kind != JAVAN_RUNTIME_KIND_OWNED_BUFFER) {
                javan_panic("invalid runtime owned buffer reference");
            }
        }

        static struct javan_object_header* javan_generated_object_header(void* value) {
            if (value == NULL) {
                return NULL;
            }
            int type_id = javan_registered_type_id(value);
            if (type_id <= 0) {
                return NULL;
            }
            return (struct javan_object_header*) value;
        }

        static void* javan_generated_object_runtime_state(void* value, int runtime_kind) {
            javan_runtime_lock_enter();
            struct javan_object_header* header = javan_generated_object_header(value);
            if (header == NULL || header->_javan_runtime_state == NULL) {
                javan_runtime_lock_leave();
                return NULL;
            }
            if (header->_javan_runtime_kind != runtime_kind) {
                javan_runtime_lock_leave();
                javan_panic("invalid generated object runtime attachment");
            }
            void* runtime_state = header->_javan_runtime_state;
            javan_runtime_lock_leave();
            return runtime_state;
        }

        static void javan_generated_object_attach_runtime_state(void* value, void* runtime_state, int runtime_kind) {
            javan_runtime_lock_enter();
            struct javan_object_header* header = javan_generated_object_header(value);
            if (header == NULL) {
                javan_runtime_lock_leave();
                javan_panic("unsupported generated object runtime attachment");
            }
            javan_allocation_node* runtime_node = javan_find_allocation_locked(runtime_state, NULL);
            if (runtime_node == NULL
                || runtime_node->kind != JAVAN_HEAP_KIND_RUNTIME
                || runtime_node->runtime_kind != runtime_kind) {
                javan_runtime_lock_leave();
                javan_panic("invalid generated object runtime attachment");
            }
            header->_javan_runtime_state = runtime_state;
            header->_javan_runtime_kind = runtime_kind;
            header->_javan_runtime_reserved = 0;
            javan_runtime_lock_leave();
        }

        static void javan_validate_runtime_managed_reference(void* value) {
            if (value == NULL) {
                return;
            }
            if (javan_runtime_class_registry_contains(value) == 0
                && javan_builtin_enum_type(value) == NULL
                && javan_find_allocation_locked(value, NULL) == NULL) {
                javan_panic("invalid runtime managed reference");
            }
        }

        static void javan_validate_runtime_container_references(javan_allocation_node* node) {
            if (node == NULL || node->kind != JAVAN_HEAP_KIND_RUNTIME || node->value == NULL) {
                return;
            }
            if (node->runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_LIST) {
                javan_object_list* list = (javan_object_list*) node->value;
                if (list->magic != JAVAN_OBJECT_LIST_MAGIC || list->length < 0 || list->capacity < 0 || list->length > list->capacity) {
                    javan_panic("invalid runtime list metadata");
                }
                javan_validate_runtime_managed_reference((void*) list->backing);
                javan_validate_owned_runtime_buffer_reference((void*) list->values);
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_SERVICE_LOADER) {
                javan_service_loader* loader = (javan_service_loader*) node->value;
                if (loader->magic != JAVAN_SERVICE_LOADER_MAGIC || loader->service_type_id <= 0
                    || loader->provider_count < 0 || loader->resolver == NULL) {
                    javan_panic("invalid service loader metadata");
                }
                javan_validate_runtime_managed_reference(loader->providers);
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_SERVICE_ITERATOR) {
                javan_service_iterator* iterator = (javan_service_iterator*) node->value;
                if (iterator->magic != JAVAN_SERVICE_ITERATOR_MAGIC || iterator->index < 0
                    || iterator->loader == NULL) {
                    javan_panic("invalid service iterator metadata");
                }
                javan_validate_runtime_managed_reference((void*) iterator->loader);
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_MAP) {
                javan_object_map* map = (javan_object_map*) node->value;
                if (map->magic != JAVAN_OBJECT_MAP_MAGIC || map->length < 0 || map->capacity < 0
                    || map->initial_capacity < 0 || (map->capacity > 0 && map->initial_capacity != 0)
                    || map->length > map->capacity) {
                    javan_panic("invalid runtime map metadata");
                }
                javan_validate_runtime_managed_reference((void*) map->backing);
                javan_validate_owned_runtime_buffer_reference((void*) map->keys);
                javan_validate_owned_runtime_buffer_reference((void*) map->values);
                javan_validate_owned_runtime_buffer_reference((void*) map->key_hashes);
                javan_validate_owned_runtime_buffer_reference((void*) map->index_buckets);
                if (map->index_capacity < 0
                    || (map->index_capacity == 0 && map->index_buckets != NULL)
                    || (map->index_capacity > 0 && map->index_buckets == NULL)
                    || (map->index_capacity > 0
                        && (map->index_capacity & (map->index_capacity - 1)) != 0)
                    || map->indexed_length < -1
                    || map->indexed_length > map->length) {
                    javan_panic("invalid runtime map index metadata");
                }
                if (map->indexed_length == map->length && map->length > 0) {
                    int indexed_entries = 0;
                    for (int bucket = 0; bucket < map->index_capacity; bucket++) {
                        int entry = map->index_buckets[bucket];
                        if (entry < 0 || entry > map->length) {
                            javan_panic("invalid runtime map index entry");
                        }
                        indexed_entries += entry == 0 ? 0 : 1;
                    }
                    if (indexed_entries != map->length) {
                        javan_panic("incomplete runtime map index");
                    }
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_STRING_BUILDER) {
                javan_string_builder* builder = (javan_string_builder*) node->value;
                if (builder->magic != JAVAN_STRING_BUILDER_MAGIC
                    || builder->length < 0
                    || builder->byte_length < 0
                    || builder->capacity < 0
                    || builder->byte_capacity < 0
                    || builder->length > builder->capacity
                    || builder->byte_length > builder->byte_capacity) {
                    javan_panic("invalid runtime string builder metadata");
                }
                if (builder->values != NULL && builder->values[builder->byte_length] != '\\0') {
                    javan_panic("invalid runtime string builder owned buffer");
                }
                javan_validate_owned_runtime_buffer_reference((void*) builder->values);
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_BUILDER
                || node->runtime_kind == JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_FACTORY) {
                javan_virtual_thread_name_state* state = (javan_virtual_thread_name_state*) node->value;
                int expected_magic = node->runtime_kind == JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_BUILDER
                    ? JAVAN_VIRTUAL_THREAD_BUILDER_MAGIC
                    : JAVAN_VIRTUAL_THREAD_FACTORY_MAGIC;
                if (state->magic != expected_magic
                    || (state->counter_mode != 0 && state->counter_mode != 1)
                    || (state->closed != 0 && state->closed != 1)) {
                    javan_panic("invalid runtime virtual thread naming metadata");
                }
                if (state->counter_mode != 0) {
                    javan_validate_runtime_managed_reference(state->counter_prefix);
                } else {
                    javan_validate_runtime_managed_reference(state->fixed_name);
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_EXECUTOR) {
                javan_virtual_thread_executor_state* state = (javan_virtual_thread_executor_state*) node->value;
                if (state->magic != JAVAN_VIRTUAL_THREAD_EXECUTOR_MAGIC
                    || (state->closed != 0 && state->closed != 1)
                    || state->threads == NULL) {
                    javan_panic("invalid runtime virtual thread executor metadata");
                }
                javan_validate_runtime_managed_reference(state->factory);
                javan_validate_runtime_managed_reference((void*) state->threads);
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_SCHEDULED_THREAD_POOL_EXECUTOR) {
                javan_scheduled_thread_pool_executor_state* state = (javan_scheduled_thread_pool_executor_state*) node->value;
                if (state->magic != JAVAN_SCHEDULED_THREAD_POOL_EXECUTOR_MAGIC
                    || state->core_pool_size < 0
                    || (state->closed != 0 && state->closed != 1)) {
                    javan_panic("invalid runtime scheduled thread pool executor metadata");
                }
                javan_validate_runtime_managed_reference(state->thread_factory);
                javan_validate_runtime_managed_reference(state->rejected_execution_handler);
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_ATOMIC_LONG) {
                javan_atomic_long_state* state = (javan_atomic_long_state*) node->value;
                if (state->magic != JAVAN_ATOMIC_LONG_MAGIC) {
                    javan_panic("invalid runtime atomic long metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_ATOMIC_INTEGER) {
                javan_atomic_integer_state* state = (javan_atomic_integer_state*) node->value;
                if (state->magic != JAVAN_ATOMIC_INTEGER_MAGIC) {
                    javan_panic("invalid runtime atomic integer metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_ATOMIC_BOOLEAN) {
                javan_atomic_boolean_state* state = (javan_atomic_boolean_state*) node->value;
                if (state->magic != JAVAN_ATOMIC_BOOLEAN_MAGIC
                    || (state->value != 0 && state->value != 1)) {
                    javan_panic("invalid runtime atomic boolean metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_ATOMIC_REFERENCE) {
                javan_atomic_reference_state* state = (javan_atomic_reference_state*) node->value;
                if (state->magic != JAVAN_ATOMIC_REFERENCE_MAGIC
                    || (state->value_is_managed != 0 && state->value_is_managed != 1)
                    || (state->value_is_managed != 0 && state->value == NULL)) {
                    javan_panic("invalid runtime atomic reference metadata");
                }
                if (state->value_is_managed != 0) {
                    javan_validate_runtime_managed_reference(state->value);
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_SECURE_RANDOM) {
                javan_secure_random_state* state = (javan_secure_random_state*) node->value;
                if (state->magic != JAVAN_SECURE_RANDOM_MAGIC) {
                    javan_panic("invalid runtime secure random metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_UUID) {
                javan_uuid_state* state = (javan_uuid_state*) node->value;
                if (state->magic != JAVAN_UUID_MAGIC
                    || (state->bytes[6] & 0xf0U) != 0x40U
                    || (state->bytes[8] & 0xc0U) != 0x80U) {
                    javan_panic("invalid runtime UUID metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_MATERIALIZED_LAMBDA) {
                javan_materialized_lambda_state* state =
                    javan_materialized_lambda_wrapper_state_unlocked(node->value);
                if (state != NULL) {
                    struct javan_object_header* header = (struct javan_object_header*) node->value;
                    javan_validate_runtime_managed_reference(header->_javan_runtime_state);
                } else {
                    state = javan_materialized_lambda_state_node_unlocked(node->value);
                    if (state == NULL) {
                        javan_panic("invalid materialized lambda metadata");
                    }
                    if (state->captures != NULL) {
                        javan_validate_owned_runtime_buffer_reference((void*) state->captures);
                    }
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_MAP_ENTRY) {
                javan_map_entry_state* state = (javan_map_entry_state*) node->value;
                if (state->magic != JAVAN_MAP_ENTRY_MAGIC) {
                    javan_panic("invalid map entry metadata");
                }
                javan_validate_runtime_managed_reference((void*) state->backing);
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_REQUEST_BUILDER) {
                javan_http_request_builder_value* builder = (javan_http_request_builder_value*) node->value;
                if (builder->magic != JAVAN_HTTP_REQUEST_BUILDER_MAGIC || builder->uri == NULL || builder->headers == NULL) {
                    javan_panic("invalid runtime http request builder metadata");
                }
                javan_validate_runtime_managed_reference((void*) builder->uri);
                javan_validate_runtime_managed_reference((void*) builder->headers);
                javan_validate_runtime_managed_reference(builder->body);
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_REQUEST) {
                javan_http_request_value* request = (javan_http_request_value*) node->value;
                if (request->magic != JAVAN_HTTP_REQUEST_MAGIC || request->uri == NULL || request->headers == NULL) {
                    javan_panic("invalid runtime http request metadata");
                }
                javan_validate_runtime_managed_reference((void*) request->uri);
                javan_validate_runtime_managed_reference((void*) request->headers);
                javan_validate_runtime_managed_reference(request->body);
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_BODY_PUBLISHER) {
                javan_http_body_publisher_value* publisher = (javan_http_body_publisher_value*) node->value;
                if (publisher->magic != JAVAN_HTTP_BODY_PUBLISHER_MAGIC
                    || (publisher->kind != JAVAN_HTTP_BODY_KIND_STRING && publisher->kind != JAVAN_HTTP_BODY_KIND_BYTE_ARRAY)
                    || publisher->value == NULL) {
                    javan_panic("invalid runtime http body publisher metadata");
                }
                javan_validate_runtime_managed_reference(publisher->value);
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_INET_ADDRESS) {
                javan_inet_address* address = (javan_inet_address*) node->value;
                if (address->magic != JAVAN_INET_ADDRESS_MAGIC
                    || address->host_address == NULL
                    || address->host_name == NULL
                    || address->canonical_host_name == NULL) {
                    javan_panic("invalid runtime inet address metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_INET_SOCKET_ADDRESS) {
                javan_inet_socket_address* address = (javan_inet_socket_address*) node->value;
                if (address->magic != JAVAN_INET_SOCKET_ADDRESS_MAGIC || address->port < 0 || address->address == NULL) {
                    javan_panic("invalid runtime inet socket address metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_SOCKET) {
                javan_socket* socket = (javan_socket*) node->value;
                if (socket->magic != JAVAN_SOCKET_MAGIC
                    || (socket->connected != 0 && socket->connected != 1)
                    || (socket->closed != 0 && socket->closed != 1)
                    || (socket->bound != 0 && socket->bound != 1)
                    || (socket->input_shutdown != 0 && socket->input_shutdown != 1)
                    || (socket->output_shutdown != 0 && socket->output_shutdown != 1)
                    || socket->local_port < -1
                    || socket->remote_port < 0
                    || socket->so_timeout < 0
                    || socket->receive_buffer_size <= 0
                    || socket->send_buffer_size <= 0
                    || (socket->tcp_no_delay != 0 && socket->tcp_no_delay != 1)
                    || (socket->keep_alive != 0 && socket->keep_alive != 1)
                    || (socket->reuse_address != 0 && socket->reuse_address != 1)
                    || socket->local_address == NULL
                    || (socket->connected != 0 && socket->remote_address == NULL)
                    || (socket->connected == 0 && socket->bound == 0 && socket->local_port != -1)
                    || (socket->connected == 0 && socket->remote_port != 0)) {
                    javan_panic("invalid runtime socket metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_SERVER_SOCKET) {
                javan_server_socket* socket = (javan_server_socket*) node->value;
                if (socket->magic != JAVAN_SERVER_SOCKET_MAGIC
                    || (socket->bound != 0 && socket->bound != 1)
                    || (socket->closed != 0 && socket->closed != 1)
                    || socket->local_port < -1
                    || socket->so_timeout < 0
                    || socket->receive_buffer_size <= 0
                    || (socket->reuse_address != 0 && socket->reuse_address != 1)
                    || (socket->bound != 0 && socket->local_address == NULL)
                    || (socket->bound == 0 && socket->local_port != -1)) {
                    javan_panic("invalid runtime server socket metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_SOCKET_INPUT_STREAM) {
                javan_socket_input_stream_value* stream = (javan_socket_input_stream_value*) node->value;
                if (stream->magic != JAVAN_SOCKET_INPUT_STREAM_MAGIC || stream->socket == NULL) {
                    javan_panic("invalid runtime socket input stream metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_SOCKET_OUTPUT_STREAM) {
                javan_socket_output_stream_value* stream = (javan_socket_output_stream_value*) node->value;
                if (stream->magic != JAVAN_SOCKET_OUTPUT_STREAM_MAGIC || stream->socket == NULL) {
                    javan_panic("invalid runtime socket output stream metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_RESOURCE_INPUT_STREAM) {
                javan_byte_input_stream_value* stream = (javan_byte_input_stream_value*) node->value;
                if (stream->magic != JAVAN_RESOURCE_INPUT_STREAM_MAGIC
                    || stream->bytes == NULL
                    || stream->length < 0
                    || stream->position < 0
                    || stream->position > stream->length) {
                    javan_panic("invalid runtime resource input stream metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_URI) {
                javan_uri_value* uri = (javan_uri_value*) node->value;
                if (uri->magic != JAVAN_URI_MAGIC
                    || uri->port < 0
                    || uri->scheme == NULL
                    || uri->host == NULL
                    || uri->target == NULL) {
                    javan_panic("invalid runtime uri metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_CLIENT) {
                javan_http_client_value* client = (javan_http_client_value*) node->value;
                if (client->magic != JAVAN_HTTP_CLIENT_MAGIC) {
                    javan_panic("invalid runtime http client metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_REQUEST_BUILDER) {
                javan_http_request_builder_value* builder = (javan_http_request_builder_value*) node->value;
                if (builder->magic != JAVAN_HTTP_REQUEST_BUILDER_MAGIC
                    || builder->uri == NULL
                    || builder->headers == NULL
                    || (builder->method != JAVAN_HTTP_METHOD_GET
                    && builder->method != JAVAN_HTTP_METHOD_POST
                    && builder->method != JAVAN_HTTP_METHOD_PUT)) {
                    javan_panic("invalid runtime http request builder metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_REQUEST) {
                javan_http_request_value* request = (javan_http_request_value*) node->value;
                if (request->magic != JAVAN_HTTP_REQUEST_MAGIC
                    || request->uri == NULL
                    || request->headers == NULL
                    || (request->method != JAVAN_HTTP_METHOD_GET
                    && request->method != JAVAN_HTTP_METHOD_POST
                    && request->method != JAVAN_HTTP_METHOD_PUT)) {
                    javan_panic("invalid runtime http request metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_BODY_PUBLISHER) {
                javan_http_body_publisher_value* publisher = (javan_http_body_publisher_value*) node->value;
                if (publisher->magic != JAVAN_HTTP_BODY_PUBLISHER_MAGIC
                    || (publisher->kind != JAVAN_HTTP_BODY_KIND_STRING && publisher->kind != JAVAN_HTTP_BODY_KIND_BYTE_ARRAY)
                    || publisher->value == NULL) {
                    javan_panic("invalid runtime http body publisher metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_BODY_HANDLER) {
                javan_http_body_handler_value* body_handler = (javan_http_body_handler_value*) node->value;
                if (body_handler->magic != JAVAN_HTTP_BODY_HANDLER_MAGIC
                    || (body_handler->kind != JAVAN_HTTP_BODY_KIND_STRING && body_handler->kind != JAVAN_HTTP_BODY_KIND_BYTE_ARRAY)) {
                    javan_panic("invalid runtime http body handler metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_RESPONSE) {
                javan_http_response_value* response = (javan_http_response_value*) node->value;
                if (response->magic != JAVAN_HTTP_RESPONSE_MAGIC || response->status_code < 0 || response->body == NULL) {
                    javan_panic("invalid runtime http response metadata");
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_SERVER) {
                javan_http_server_value* server = (javan_http_server_value*) node->value;
                if (server->magic != JAVAN_HTTP_SERVER_MAGIC
                    || (server->started != 0 && server->started != 1)
                    || (server->stopped != 0 && server->stopped != 1)
                    || (server->context_registered != 0 && server->context_registered != 1)
                    || server->socket == NULL
                    || (server->context_registered != 0 && (server->path == NULL || server->handler == NULL))) {
                    javan_panic("invalid runtime http server metadata");
                }
                javan_validate_runtime_managed_reference((void*) server->socket);
                javan_validate_runtime_managed_reference(server->handler);
                javan_validate_runtime_managed_reference(server->worker);
                javan_validate_runtime_managed_reference(server->active_exchange);
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_EXCHANGE) {
                javan_http_exchange_value* exchange = (javan_http_exchange_value*) node->value;
                if (exchange->magic != JAVAN_HTTP_EXCHANGE_MAGIC
                    || (exchange->response_headers_sent != 0 && exchange->response_headers_sent != 1)
                    || (exchange->closed != 0 && exchange->closed != 1)
                    || (exchange->chunked != 0 && exchange->chunked != 1)
                    || (exchange->write_active != 0 && exchange->write_active != 1)
                    || (exchange->close_requested != 0 && exchange->close_requested != 1)
                    || exchange->response_length < -2LL
                    || exchange->response_written < 0LL
                    || exchange->socket == NULL
                    || exchange->request_method == NULL
                    || exchange->request_uri == NULL
                    || exchange->request_headers == NULL
                    || exchange->request_body == NULL) {
                    javan_panic("invalid runtime http exchange metadata");
                }
                javan_validate_runtime_managed_reference((void*) exchange->socket);
                javan_validate_runtime_managed_reference(exchange->request_method);
                javan_validate_runtime_managed_reference(exchange->request_uri);
                javan_validate_runtime_managed_reference(exchange->request_headers);
                javan_validate_runtime_managed_reference(exchange->request_body);
                javan_validate_runtime_managed_reference(exchange->response_body);
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_HEADERS) {
                javan_http_headers_value* headers = (javan_http_headers_value*) node->value;
                if (headers->magic != JAVAN_HTTP_HEADERS_MAGIC || headers->request == NULL) {
                    javan_panic("invalid runtime http headers metadata");
                }
                javan_validate_runtime_managed_reference(headers->request);
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_EXCHANGE_INPUT_STREAM) {
                javan_byte_input_stream_value* stream = (javan_byte_input_stream_value*) node->value;
                if (stream->magic != JAVAN_HTTP_EXCHANGE_INPUT_STREAM_MAGIC
                    || stream->bytes == NULL
                    || stream->length < 0
                    || stream->position < 0
                    || stream->position > stream->length) {
                    javan_panic("invalid runtime http request body metadata");
                }
                javan_validate_runtime_managed_reference(stream->bytes);
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_CONTEXT) {
                javan_http_context_value* context = (javan_http_context_value*) node->value;
                if (context->magic != JAVAN_HTTP_CONTEXT_MAGIC || context->server == NULL) {
                    javan_panic("invalid runtime http context metadata");
                }
                javan_validate_runtime_managed_reference((void*) context->server);
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_EXCHANGE_OUTPUT_STREAM) {
                javan_http_exchange_output_stream_value* stream = (javan_http_exchange_output_stream_value*) node->value;
                if (stream->magic != JAVAN_HTTP_EXCHANGE_OUTPUT_STREAM_MAGIC || stream->exchange == NULL) {
                    javan_panic("invalid runtime http exchange output stream metadata");
                }
                javan_validate_runtime_managed_reference((void*) stream->exchange);
            }
        }

        void* javan_default_object_string(void* value, int hash) {
            const int type = javan_object_registered_type_id(value);
            JavanTypeDescriptor* descriptor = javan_type_descriptor_for(type);
            const char* name = descriptor == NULL ? NULL : descriptor->name;
            javan_allocation_metadata snapshot;
            if (name == NULL && javan_find_allocation(value, &snapshot) != 0) {
                if (snapshot.runtime_kind == JAVAN_RUNTIME_KIND_PLAIN_OBJECT) name = "java.lang.Object";
                else if (snapshot.kind == JAVAN_HEAP_KIND_ARRAY) name = snapshot.array_class_name;
            }
            if (name == NULL) {
                javan_panic("unsupported default object string type");
                return NULL;
            }
            char hex[9];
            snprintf(hex, sizeof(hex), "%x", (unsigned int) (uint32_t) hash);
            const size_t name_length = strlen(name);
            const size_t hex_length = strlen(hex);
            char* text = (char*) malloc(name_length + hex_length + 2);
            if (text == NULL) {
                javan_panic("out of memory");
                return NULL;
            }
            memcpy(text, name, name_length);
            text[name_length] = '@';
            memcpy(text + name_length + 1, hex, hex_length + 1);
            void* result = javan_string_from(text);
            free(text);
            return result;
        }

        void* javan_printable_object_string(void* value) {
            if (value == NULL) {
                return (void*) "null";
            }
            if (javan_is_system_class_loader(value) != 0) {
                return (void*) "java.lang.ClassLoader$System";
            }
            if (javan_runtime_class_registry_contains(value) != 0) {
                return javan_runtime_class_get_name(value);
            }
            javan_allocation_metadata snapshot;
            if (javan_find_allocation(value, &snapshot) == 0) {
                return value;
            }
            if (snapshot.runtime_kind == JAVAN_RUNTIME_KIND_PLAIN_OBJECT || snapshot.kind == JAVAN_HEAP_KIND_ARRAY) {
                return javan_default_object_string(value, javan_record_reference_identity_hash_code(value));
            }
            if (snapshot.runtime_kind == JAVAN_RUNTIME_KIND_STRING) {
                return value;
            }
            if (snapshot.runtime_kind == JAVAN_RUNTIME_KIND_STRING_BUILDER) {
                return javan_stringbuilder_to_string(value);
            }
            if (snapshot.runtime_kind == JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_BUILDER) {
                return javan_virtual_thread_builder_to_string(value);
            }
            if (snapshot.runtime_kind == JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_FACTORY) {
                return javan_virtual_thread_factory_to_string(value);
            }
            if (snapshot.runtime_kind == JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_EXECUTOR) {
                return javan_virtual_thread_executor_to_string(value);
            }
            if (snapshot.runtime_kind == JAVAN_RUNTIME_KIND_INET_SOCKET_ADDRESS) {
                return javan_inet_socket_address_to_string(value);
            }
            if (snapshot.runtime_kind == JAVAN_RUNTIME_KIND_UUID) {
                return javan_uuid_to_string(value);
            }
            if (snapshot.type_id == JAVAN_TYPE_JAVA_LANG_INTEGER) {
                return javan_string_value_of_int(javan_integer_int_value(value));
            }
            if (snapshot.type_id == JAVAN_TYPE_JAVA_LANG_LONG) {
                return javan_string_value_of_long(javan_long_long_value(value));
            }
            if (snapshot.type_id == JAVAN_TYPE_JAVA_LANG_FLOAT) {
                return javan_string_value_of_float(javan_float_float_value(value));
            }
            if (snapshot.type_id == JAVAN_TYPE_JAVA_LANG_DOUBLE) {
                return javan_string_value_of_double(javan_double_double_value(value));
            }
            if (snapshot.type_id == JAVAN_TYPE_JAVA_LANG_BOOLEAN) {
                return javan_string_value_of_bool(javan_boolean_boolean_value(value));
            }
            if (snapshot.type_id == JAVAN_TYPE_JAVA_LANG_BYTE) {
                return javan_string_value_of_int(javan_byte_byte_value(value));
            }
            if (snapshot.type_id == JAVAN_TYPE_JAVA_LANG_SHORT) {
                return javan_string_value_of_int(javan_short_short_value(value));
            }
            if (snapshot.type_id == JAVAN_TYPE_JAVA_LANG_CHARACTER) {
                return javan_string_value_of_char(javan_character_char_value(value));
            }
            if (snapshot.type_id == JAVAN_TYPE_JAVA_TIME_FORMAT_DATE_TIME_FORMATTER) {
                return (void*) "DateTimeFormatter";
            }
            if (snapshot.type_id == JAVAN_TYPE_JAVA_TIME_FORMAT_DATE_TIME_FORMATTER_BUILDER) {
                return (void*) "DateTimeFormatterBuilder";
            }
            if (snapshot.type_id == JAVAN_TYPE_JAVA_TIME_FORMAT_TEXT_STYLE) {
                return (void*) "TextStyle";
            }
            if (snapshot.type_id == JAVAN_TYPE_JAVA_UTIL_LOCALE) {
                return (void*) "Locale";
            }
            if (snapshot.type_id == JAVAN_TYPE_JAVA_NIO_CHARSET_CHARSET) {
                return (void*) "UTF-8";
            }
            javan_panic("unsupported printable object");
            return (void*) "unsupported printable object";
        }

        void javan_validate_heap_metadata(void) {
            javan_runtime_lock_enter();
            javan_runtime_class_registry_validate_unlocked();
            if (javan_allocation_index.capacity < 0 || javan_allocation_index.length < 0) {
                javan_panic("invalid heap allocation index");
            }
            if (javan_allocation_index.capacity == 0) {
                if (javan_allocation_index.values != NULL
                    || javan_allocation_index.nodes != NULL
                    || javan_allocation_index.length != 0) {
                    javan_panic("invalid heap allocation index");
                }
            } else {
                if (javan_allocation_index.values == NULL
                    || javan_allocation_index.nodes == NULL
                    || (javan_allocation_index.capacity & (javan_allocation_index.capacity - 1)) != 0
                    || javan_allocation_index.length >= javan_allocation_index.capacity
                    || javan_allocation_index.length
                        >= javan_allocation_index.capacity - javan_allocation_index.length) {
                    javan_panic("invalid heap allocation index");
                }
                int indexed_allocations = 0;
                for (int index = 0; index < javan_allocation_index.capacity; index++) {
                    void* indexed_value = javan_allocation_index.values[index];
                    javan_allocation_node* indexed_node = javan_allocation_index.nodes[index];
                    if ((indexed_value == NULL) != (indexed_node == NULL)) {
                        javan_panic("invalid heap allocation index");
                    }
                    if (indexed_value != NULL) {
                        if (javan_allocation_registry_lookup(indexed_value) != indexed_node) {
                            javan_panic("invalid heap allocation index");
                        }
                        indexed_allocations++;
                    }
                }
                if (indexed_allocations != javan_allocation_index.length) {
                    javan_panic("invalid heap allocation index");
                }
            }
            for (int index = 0; index < JAVAN_ALLOCATION_CACHE_SIZE; index++) {
                void* cached_value = javan_allocation_cache_values[index];
                javan_allocation_node* cached_node = javan_allocation_cache_nodes[index];
                if ((cached_value == NULL) != (cached_node == NULL)
                    || (cached_value != NULL && javan_allocation_registry_lookup(cached_value) != cached_node)) {
                    javan_panic("invalid heap allocation cache");
                }
            }
            unsigned long live_allocations = 0;
            unsigned long live_bytes = 0;
            javan_allocation_node* node = javan_allocations;
            while (node != NULL) {
                if (node->value == NULL || node->base == NULL) {
                    javan_panic("invalid heap allocation metadata");
                }
                if (javan_allocation_registry_lookup(node->value) != node) {
                    javan_panic("heap allocation index mismatch");
                }
                if (node->size == 0) {
                    javan_panic("invalid heap allocation size");
                }
                if (node->kind != JAVAN_HEAP_KIND_RUNTIME
                    && node->kind != JAVAN_HEAP_KIND_OBJECT
                    && node->kind != JAVAN_HEAP_KIND_ARRAY
                    && node->kind != JAVAN_HEAP_KIND_EXPORT) {
                    javan_panic("invalid heap allocation kind");
                }
                if (node->collectible != 0 && node->collectible != 1) {
                    javan_panic("invalid heap allocation collectibility");
                }
                if (node->kind == JAVAN_HEAP_KIND_OBJECT && node->type_id > 0) {
                    struct javan_object_header* header = (struct javan_object_header*) node->value;
                    if ((header->_javan_runtime_state == NULL && header->_javan_runtime_kind != JAVAN_RUNTIME_KIND_NONE)
                        || (header->_javan_runtime_state != NULL && header->_javan_runtime_kind == JAVAN_RUNTIME_KIND_NONE)) {
                        javan_panic("invalid generated object runtime attachment");
                    }
                    if (header->_javan_runtime_state != NULL) {
                        javan_allocation_node* attached = javan_find_allocation_locked(header->_javan_runtime_state, NULL);
                        if (attached == NULL
                            || attached->kind != JAVAN_HEAP_KIND_RUNTIME
                            || attached->runtime_kind != header->_javan_runtime_kind) {
                            javan_panic("invalid generated object runtime attachment");
                        }
                    }
                }
                if (node->runtime_kind != JAVAN_RUNTIME_KIND_NONE
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_OBJECT_LIST
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_OBJECT_ITERATOR
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_OBJECT_MAP
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_MAP_ENTRY
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_OPTIONAL
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_STRING
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_PROCESS_RESULT
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_STRING_BUILDER
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_OWNED_BUFFER
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_INET_ADDRESS
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_INET_SOCKET_ADDRESS
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_SOCKET
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_SERVER_SOCKET
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_SOCKET_INPUT_STREAM
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_SOCKET_OUTPUT_STREAM
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_RESOURCE_INPUT_STREAM
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_URI
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_HTTP_CLIENT
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_HTTP_REQUEST_BUILDER
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_HTTP_REQUEST
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_HTTP_BODY_PUBLISHER
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_HTTP_BODY_HANDLER
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_HTTP_RESPONSE
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_HTTP_SERVER
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_HTTP_CONTEXT
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_HTTP_EXCHANGE
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_HTTP_EXCHANGE_OUTPUT_STREAM
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_HTTP_HEADERS
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_HTTP_EXCHANGE_INPUT_STREAM
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_BUILDER
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_FACTORY
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_EXECUTOR
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_CLASS
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_SCHEDULED_THREAD_POOL_EXECUTOR
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_ATOMIC_LONG
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_ATOMIC_INTEGER
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_ATOMIC_BOOLEAN
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_ATOMIC_REFERENCE
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_MATERIALIZED_LAMBDA
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_THROWABLE_STATE
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_CAUGHT_THROWABLE
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_SECURE_RANDOM
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_UUID
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_METHOD
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_CONSTRUCTOR
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_FIELD
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_SERVICE_LOADER
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_SERVICE_ITERATOR
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_PLAIN_OBJECT) {
                    javan_panic("invalid runtime allocation kind");
                }
                javan_validate_runtime_container_references(node);
                live_allocations++;
                live_bytes += node->size;
                node = node->next;
            }
            if (live_allocations != javan_live_allocations_value || live_bytes != javan_live_allocated_bytes_value) {
                javan_panic("heap accounting mismatch");
            }
            if (live_allocations != (unsigned long) javan_allocation_index.length) {
                javan_panic("heap allocation index mismatch");
            }
            if (javan_type_descriptor_count_value < 0) {
                javan_panic("invalid type descriptor count");
            }
            if (javan_type_descriptor_count_value > 0 && javan_type_descriptors_value == NULL) {
                javan_panic("invalid type descriptor inventory");
            }
            for (int index = 0; index < javan_type_descriptor_count_value; index++) {
                JavanTypeDescriptor descriptor = javan_type_descriptors_value[index];
                if (descriptor.type_id == 0 || descriptor.name == NULL || descriptor.object_field_count < 0) {
                    javan_panic("invalid type descriptor");
                }
                if (descriptor.object_field_count > 0 && descriptor.object_field_offsets == NULL) {
                    javan_panic("invalid type field descriptor");
                }
            }
            if (javan_static_root_count_value < 0) {
                javan_panic("invalid static root count");
            }
            if (javan_static_root_count_value > 0 && javan_static_roots_value == NULL) {
                javan_panic("invalid static root inventory");
            }
            for (int index = 0; index < javan_static_root_count_value; index++) {
                if (javan_static_roots_value[index] == NULL) {
                    javan_panic("invalid static root slot");
                }
            }
            int depth = 0;
            int root_count = 0;
            javan_root_frame* frame = javan_root_frames_value;
            while (frame != NULL) {
                if (frame->count < 0 || (frame->count > 0 && frame->roots == NULL)) {
                    javan_panic("invalid root frame");
                }
                for (int index = 0; index < frame->count; index++) {
                    if (frame->roots[index] == NULL) {
                        javan_panic("invalid root frame slot");
                    }
                }
                depth++;
                root_count += frame->count;
                frame = frame->next;
            }
            if (depth != javan_root_frame_depth_value || root_count != javan_frame_root_count_value) {
                javan_panic("root frame accounting mismatch");
            }
            if (javan_thread_root_count_value < 0) {
                javan_panic("invalid thread root count");
            }
            if (javan_thread_root_capacity_value < javan_thread_root_count_value) {
                javan_panic("invalid thread root capacity");
            }
            if (javan_thread_root_capacity_value > 0
                && (javan_thread_roots_value == NULL || javan_thread_root_frame_heads_value == NULL)) {
                javan_panic("invalid thread root inventory");
            }
            for (int index = 0; index < javan_thread_root_count_value; index++) {
                if (javan_thread_roots_value[index] == NULL) {
                    javan_panic("invalid thread root slot");
                }
                for (int next = index + 1; next < javan_thread_root_count_value; next++) {
                    if (javan_thread_roots_value[index] == javan_thread_roots_value[next]) {
                        javan_panic("duplicate thread root");
                    }
                }
            }
            javan_runtime_lock_leave();
        }

        static void javan_heap_stress_init(void) {
            if (javan_heap_stress_initialized != 0) {
                return;
            }
            javan_heap_stress_initialized = 1;
            const char* value = getenv("JAVAN_GC_STRESS");
            if (value == NULL || value[0] == '\\0') {
                return;
            }
            char* end = NULL;
            unsigned long interval = strtoul(value, &end, 10);
            if (end == value) {
                interval = 1;
            }
            javan_heap_stress_interval = interval;
        }

        static void javan_heap_maybe_validate(void) {
            javan_heap_stress_init();
            if (javan_heap_stress_interval == 0) {
                return;
            }
            javan_heap_stress_ticks++;
            if ((javan_heap_stress_ticks % javan_heap_stress_interval) == 0) {
                javan_validate_heap_metadata();
            }
        }

        static void javan_allocation_limit_init(void) {
            if (javan_allocation_limit_initialized != 0) {
                return;
            }
            javan_allocation_limit_initialized = 1;
            const char* value = getenv("JAVAN_MAX_ALLOCATION_BYTES");
            char* end = NULL;
            unsigned long limit = 0;
            if (value != NULL && value[0] != '\\0') {
                limit = strtoul(value, &end, 10);
                if (end != value && limit > 0) {
                    javan_max_allocation_bytes = limit;
                }
            }
            value = getenv("JAVAN_HEAP_LIMIT_BYTES");
            if (value != NULL && value[0] != '\\0') {
                end = NULL;
                limit = strtoul(value, &end, 10);
                if (end != value && limit > 0) {
                    javan_heap_limit_bytes = limit;
                }
            }
        }

        static void javan_check_allocation_size(unsigned long size) {
            javan_allocation_limit_init();
            if (javan_max_allocation_bytes > 0 && size > javan_max_allocation_bytes) {
                javan_panic("out of memory");
            }
        }

        static int javan_heap_limit_exceeded(unsigned long size) {
            javan_allocation_limit_init();
            if (javan_heap_limit_bytes == 0 || javan_allocator_cleaning != 0) {
                return 0;
            }
            if (size > ULONG_MAX - javan_live_allocated_bytes_value) {
                return 1;
            }
            return javan_live_allocated_bytes_value + size > javan_heap_limit_bytes;
        }

        static int javan_heap_limit_growth_exceeded(unsigned long old_size, unsigned long new_size) {
            javan_allocation_limit_init();
            if (javan_heap_limit_bytes == 0 || javan_allocator_cleaning != 0 || new_size <= old_size) {
                return 0;
            }
            unsigned long growth = new_size - old_size;
            if (growth > ULONG_MAX - javan_live_allocated_bytes_value) {
                return 1;
            }
            return javan_live_allocated_bytes_value + growth > javan_heap_limit_bytes;
        }

        static unsigned long javan_adaptive_gc_next_threshold(unsigned long live, unsigned long minimum) {
            unsigned long growth = live > minimum ? live : minimum;
            return growth > ULONG_MAX - live ? ULONG_MAX : live + growth;
        }

        static void javan_adaptive_gc_rearm(void) {
            javan_adaptive_gc_next_bytes = javan_adaptive_gc_next_threshold(
                javan_live_allocated_bytes_value,
                JAVAN_ADAPTIVE_GC_MIN_BYTES
            );
            javan_adaptive_gc_next_allocations = javan_adaptive_gc_next_threshold(
                javan_live_allocations_value,
                JAVAN_ADAPTIVE_GC_MIN_ALLOCATIONS
            );
        }

        static int javan_adaptive_gc_allocation_exceeded(unsigned long size) {
            javan_allocation_limit_init();
            if (javan_heap_limit_bytes != 0 || javan_gc_enabled_value == 0
                || javan_gc_collecting != 0 || javan_allocator_cleaning != 0) {
                return 0;
            }
            return size > ULONG_MAX - javan_live_allocated_bytes_value
                || javan_live_allocated_bytes_value + size > javan_adaptive_gc_next_bytes
                || javan_live_allocations_value >= javan_adaptive_gc_next_allocations;
        }

        static int javan_adaptive_gc_reallocation_exceeded(unsigned long old_size, unsigned long new_size) {
            if (new_size <= old_size) {
                return 0;
            }
            return javan_adaptive_gc_allocation_exceeded(new_size - old_size);
        }

        static void javan_prepare_allocation(unsigned long size) {
            javan_check_allocation_size(size);
            if (javan_heap_limit_exceeded(size)) {
                javan_gc_collect();
                if (javan_heap_limit_exceeded(size)) {
                    javan_panic("out of memory");
                }
            } else if (javan_adaptive_gc_allocation_exceeded(size)) {
                javan_gc_collect();
            }
            if (javan_live_allocations_value == ULONG_MAX
                || size > ULONG_MAX - javan_live_allocated_bytes_value) {
                javan_panic("out of memory");
            }
        }

        static void javan_prepare_reallocation(unsigned long old_size, unsigned long new_size) {
            javan_check_allocation_size(new_size);
            if (javan_heap_limit_growth_exceeded(old_size, new_size)) {
                javan_gc_collect();
                if (javan_heap_limit_growth_exceeded(old_size, new_size)) {
                    javan_panic("out of memory");
                }
            } else if (javan_adaptive_gc_reallocation_exceeded(old_size, new_size)) {
                javan_gc_collect();
            }
            if (new_size > old_size
                && new_size - old_size > ULONG_MAX - javan_live_allocated_bytes_value) {
                javan_panic("out of memory");
            }
        }

        static void* javan_calloc_checked(unsigned long size) {
            void* value = calloc(1, size);
            if (value == NULL) {
                javan_gc_collect();
                value = calloc(1, size);
                if (value == NULL) {
                    javan_panic("out of memory");
                }
            }
            return value;
        }

        static void* javan_raw_calloc_retry(unsigned long size) {
            void* value = calloc(1, size);
            if (value == NULL) {
                javan_gc_collect();
                value = calloc(1, size);
            }
            return value;
        }
        """;
    private static final String SOURCE_HEAP_BOXED_CLASSES = """
        typedef struct {
            int type_id;
            const char* binary_name;
        } javan_platform_class_entry;

        static const javan_platform_class_entry javan_platform_class_entries[] = {
            {JAVAN_TYPE_JAVA_LANG_INTEGER, "java.lang.Integer"},
            {JAVAN_TYPE_JAVA_LANG_LONG, "java.lang.Long"},
            {JAVAN_TYPE_JAVA_LANG_FLOAT, "java.lang.Float"},
            {JAVAN_TYPE_JAVA_LANG_DOUBLE, "java.lang.Double"},
            {JAVAN_TYPE_JAVA_LANG_BOOLEAN, "java.lang.Boolean"},
            {JAVAN_TYPE_JAVA_LANG_BYTE, "java.lang.Byte"},
            {JAVAN_TYPE_JAVA_LANG_SHORT, "java.lang.Short"},
            {JAVAN_TYPE_JAVA_LANG_CHARACTER, "java.lang.Character"},
            {JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_INTEGER, "java.util.concurrent.atomic.AtomicInteger"},
            {JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_LONG, "java.util.concurrent.atomic.AtomicLong"}
        };

        """;
    private static final String SOURCE_HEAP_ALLOC_HEAD = """
        static void* javan_alloc_with_root_and_kind(unsigned long size, void** root_slot, int runtime_kind) {
            javan_runtime_lock_enter();
            unsigned long actual_size = size == 0 ? 1 : size;
            javan_prepare_allocation(actual_size);
            void* value = javan_calloc_checked(actual_size);
            if (javan_allocator_cleaning == 0) {
                javan_track_allocation(value, value, actual_size, JAVAN_HEAP_KIND_RUNTIME, 0, runtime_kind);
            }
            if (root_slot != NULL) {
                *root_slot = value;
            }
            javan_runtime_lock_leave();
            return value;
        }

        static void* javan_alloc_with_root(unsigned long size, void** root_slot) {
            return javan_alloc_with_root_and_kind(size, root_slot, JAVAN_RUNTIME_KIND_NONE);
        }

        void* javan_alloc(unsigned long size) {
            return javan_alloc_with_root(size, NULL);
        }

        static void* javan_alloc_rooted(unsigned long size, void** root_slot) {
            if (root_slot == NULL) {
                javan_panic("missing runtime allocation root");
            }
            return javan_alloc_with_root(size, root_slot);
        }

        static void* javan_alloc_runtime_rooted(unsigned long size, void** root_slot, int runtime_kind) {
            if (root_slot == NULL) {
                javan_panic("missing runtime allocation root");
            }
            if (runtime_kind == JAVAN_RUNTIME_KIND_NONE) {
                javan_panic("missing runtime allocation kind");
            }
            return javan_alloc_with_root_and_kind(size, root_slot, runtime_kind);
        }

        void javan_plain_object_new_into(void** result) {
            (void) javan_alloc_runtime_rooted(sizeof(unsigned char), result, JAVAN_RUNTIME_KIND_PLAIN_OBJECT);
        }

        static char* javan_string_alloc(unsigned long size) {
            char* value = (char*) javan_alloc(size);
            javan_update_runtime_allocation_kind((void*) value, JAVAN_RUNTIME_KIND_STRING);
            return value;
        }

        static void* javan_export_alloc(unsigned long size) {
            javan_runtime_lock_enter();
            unsigned long actual_size = size == 0 ? 1 : size;
            javan_prepare_allocation(actual_size);
            if (actual_size > ULONG_MAX - sizeof(javan_export_header)) {
                javan_runtime_lock_leave();
                javan_panic("out of memory");
            }
            unsigned long total_size = actual_size + sizeof(javan_export_header);
            javan_export_header* header = (javan_export_header*) javan_calloc_checked(total_size);
            header->magic = JAVAN_EXPORT_ALLOCATION_MAGIC;
            header->size = actual_size;
            void* value = (void*) (header + 1);
            if (javan_allocator_cleaning == 0) {
                javan_track_allocation(
                    value,
                    (void*) header,
                    actual_size,
                    JAVAN_HEAP_KIND_EXPORT,
                    0,
                    JAVAN_RUNTIME_KIND_NONE
                );
            }
            javan_runtime_lock_leave();
            return value;
        }

        static void* javan_realloc_tracked(void* value, unsigned long size, int validate_after) {
            javan_runtime_lock_enter();
            if (value == NULL) {
                javan_runtime_lock_leave();
                return javan_alloc(size);
            }
            if (javan_runtime_class_registry_contains(value) != 0) {
                javan_runtime_lock_leave();
                javan_panic("cannot reallocate runtime class metadata");
            }
            unsigned long actual_size = size == 0 ? 1 : size;
            javan_allocation_node* node = javan_find_allocation_locked(value, NULL);
            if (node == NULL) {
                javan_runtime_lock_leave();
                javan_panic("unknown runtime allocation");
            }
            if (node->base != value) {
                javan_runtime_lock_leave();
                javan_panic("cannot reallocate exported runtime allocation");
            }
            javan_prepare_reallocation(node->size, actual_size);
            uintptr_t original_address = (uintptr_t) value;
            void* next = realloc(value, actual_size);
            if (next == NULL) {
                javan_gc_collect();
                next = realloc(value, actual_size);
                if (next == NULL) {
                    javan_panic("out of memory");
                }
            }
            javan_account_realloc(node->size, actual_size);
            if ((uintptr_t) next != original_address) {
                javan_allocation_cache_remove((void*) original_address);
                javan_allocation_registry_remove((void*) original_address);
            }
            node->value = next;
            node->base = next;
            node->size = actual_size;
            javan_allocation_cache_store(next, node);
            javan_allocation_registry_put(next, node);
            if (validate_after != 0) {
                javan_heap_maybe_validate();
            }
            javan_runtime_lock_leave();
            return next;
        }

        static void* javan_realloc(void* value, unsigned long size) {
            return javan_realloc_tracked(value, size, 1);
        }

        static void* javan_realloc_owned_buffer(void* value, unsigned long size) {
            return javan_realloc_tracked(value, size, 0);
        }

        static void javan_object_registry_remove(void* value);

        static void javan_free_owned_runtime_buffer(void* value) {
            javan_runtime_lock_enter();
            if (value == NULL) {
                javan_runtime_lock_leave();
                return;
            }
            if (javan_runtime_class_registry_contains(value) != 0) {
                javan_runtime_lock_leave();
                javan_panic("cannot free runtime class metadata");
            }
            javan_allocation_node* previous = NULL;
            javan_allocation_node* node = javan_find_allocation_locked(value, &previous);
            if (node == NULL) {
                javan_runtime_lock_leave();
                return;
            }
            if (node->kind != JAVAN_HEAP_KIND_RUNTIME || node->runtime_kind != JAVAN_RUNTIME_KIND_OWNED_BUFFER) {
                javan_runtime_lock_leave();
                javan_panic("invalid owned runtime buffer");
            }
            if (previous == NULL) {
                javan_allocations = node->next;
            } else {
                previous->next = node->next;
            }
            unsigned long size = node->size;
            void* base = node->base;
            javan_allocation_cache_remove(value);
            javan_allocation_registry_remove(value);
            free(node);
            free(base);
            javan_account_free(size);
            javan_runtime_lock_leave();
        }

        static void javan_release_runtime_owned_buffers(javan_allocation_node* node) {
            if (node == NULL || node->kind != JAVAN_HEAP_KIND_RUNTIME) {
                return;
            }
            if (node->runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_LIST) {
                javan_object_list* list = (javan_object_list*) node->value;
                if (list != NULL && list->magic == JAVAN_OBJECT_LIST_MAGIC) {
                    javan_free_owned_runtime_buffer((void*) list->values);
                    list->backing = NULL;
                    list->values = NULL;
                    list->capacity = 0;
                    list->length = 0;
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_MAP) {
                javan_object_map* map = (javan_object_map*) node->value;
                if (map != NULL && map->magic == JAVAN_OBJECT_MAP_MAGIC) {
                    javan_free_owned_runtime_buffer((void*) map->keys);
                    javan_free_owned_runtime_buffer((void*) map->values);
                    javan_free_owned_runtime_buffer((void*) map->key_hashes);
                    javan_free_owned_runtime_buffer((void*) map->index_buckets);
                    map->backing = NULL;
                    map->keys = NULL;
                    map->values = NULL;
                    map->key_hashes = NULL;
                    map->index_buckets = NULL;
                    map->capacity = 0;
                    map->initial_capacity = 0;
                    map->index_capacity = 0;
                    map->indexed_length = -1;
                    map->length = 0;
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_STRING_BUILDER) {
                javan_string_builder* builder = (javan_string_builder*) node->value;
                if (builder != NULL && builder->magic == JAVAN_STRING_BUILDER_MAGIC) {
                    javan_free_owned_runtime_buffer((void*) builder->values);
                    builder->values = NULL;
                    builder->capacity = 0;
                    builder->byte_capacity = 0;
                    builder->length = 0;
                    builder->byte_length = 0;
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_PROCESS_RESULT) {
                javan_process_result* result = (javan_process_result*) node->value;
                if (result != NULL) {
                    char* stdout_value = result->stdout_value;
                    char* stderr_value = result->stderr_value;
                    result->stdout_value = NULL;
                    result->stderr_value = NULL;
                    javan_free(stdout_value);
                    if (stderr_value != stdout_value) {
                        javan_free(stderr_value);
                    }
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_SOCKET) {
                javan_socket* socket = (javan_socket*) node->value;
                if (socket != NULL && socket->fd != JAVAN_SOCKET_INVALID) {
                    javan_socket_native_close(socket->fd);
                    socket->fd = JAVAN_SOCKET_INVALID;
                    socket->closed = 1;
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_SERVER_SOCKET) {
                javan_server_socket* socket = (javan_server_socket*) node->value;
                if (socket != NULL && socket->fd != JAVAN_SOCKET_INVALID) {
                    javan_socket_native_close(socket->fd);
                    socket->fd = JAVAN_SOCKET_INVALID;
                    socket->closed = 1;
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_SERVER) {
                javan_http_server_value* server = (javan_http_server_value*) node->value;
                if (server != NULL && server->socket != NULL) {
                    javan_server_socket_close((void*) server->socket);
                }
            } else if (node->runtime_kind == JAVAN_RUNTIME_KIND_HTTP_EXCHANGE) {
                javan_http_exchange_value* exchange = (javan_http_exchange_value*) node->value;
                if (exchange != NULL && exchange->socket != NULL) {
                    javan_socket_close((void*) exchange->socket);
                    exchange->closed = 1;
                }
            }
        }

        static void javan_release_thread_native_state(javan_thread* thread);
        static javan_object_map* javan_map_checked(void* value);
        static void javan_map_ensure_capacity(javan_object_map* map, int required);
        static void javan_map_remove_at_index(javan_object_map* map, int index);
        static int javan_map_has_custom_key(void* key);
        void javan_hashmap_new_into(void** result);
        void* javan_hashmap_new(void);
        void* javan_map_remove(void* value, void* key);
        int javan_map_remove_entry(void* value, void* key, void* expected_value);
        void* javan_materialized_lambda_new(int target_id);
        int javan_materialized_lambda_target_id(void* value);
        static javan_thread* javan_current_thread_object(void);

        void javan_free(void* value) {
            javan_runtime_lock_enter();
            if (value == NULL) {
                javan_runtime_lock_leave();
                return;
            }
            if (javan_runtime_class_registry_contains(value) != 0) {
                javan_runtime_lock_leave();
                javan_panic("cannot free runtime class metadata");
            }
            javan_allocation_node* previous = NULL;
            javan_allocation_node* node = javan_find_allocation_locked(value, &previous);
            if (node == NULL) {
                javan_runtime_lock_leave();
                javan_panic("unknown runtime allocation");
            }
            javan_release_runtime_owned_buffers(node);
            previous = NULL;
            node = javan_find_allocation_locked(value, &previous);
            if (node == NULL) {
                javan_runtime_lock_leave();
                return;
            }
            if (previous == NULL) {
                javan_allocations = node->next;
            } else {
                previous->next = node->next;
            }
            if (node->kind == JAVAN_HEAP_KIND_OBJECT) {
                if (node->type_id == JAVAN_TYPE_JAVA_LANG_THREAD) {
                    javan_release_thread_native_state((javan_thread*) node->value);
                }
                javan_object_registry_remove(value);
            }
            void* base = node->base;
            javan_account_free(node->size);
            javan_allocation_cache_remove(value);
            javan_allocation_registry_remove(value);
            free(node);
            free(base);
            javan_heap_maybe_validate();
            javan_runtime_lock_leave();
        }

        typedef struct {
            void** values;
            int* type_ids;
            int length;
            int capacity;
        } javan_object_registry;

        static javan_object_registry javan_objects = { NULL, NULL, 0, 0 };

        static unsigned long javan_registry_hash(void* value) {
            uintptr_t raw = (uintptr_t) value;
            raw >>= 3;
            raw ^= raw >> 17;
            raw *= (uintptr_t) 0xed5ad4bbU;
            raw ^= raw >> 11;
            return (unsigned long) raw;
        }

        static int javan_registry_slot(void** values, int capacity, void* value) {
            unsigned long hash = javan_registry_hash(value);
            int index = (int) (hash & (unsigned long) (capacity - 1));
            while (values[index] != NULL && values[index] != value) {
                index = (index + 1) & (capacity - 1);
            }
            return index;
        }
        """;

    private static final String SOURCE_HEAP_TAIL_B = """
        static void javan_allocation_registry_reinsert(
            void** values,
            javan_allocation_node** nodes,
            int capacity,
            void* value,
            javan_allocation_node* node
        ) {
            int index = javan_registry_slot(values, capacity, value);
            values[index] = value;
            nodes[index] = node;
        }

        static int javan_allocation_registry_ensure_capacity(int required) {
            if (required <= 0 || required > INT_MAX / 2) {
                return 0;
            }
            int old_capacity = javan_allocation_index.capacity;
            void** old_values = javan_allocation_index.values;
            javan_allocation_node** old_nodes = javan_allocation_index.nodes;
            if (old_capacity < 0
                || (old_capacity > 0 && (old_capacity & (old_capacity - 1)) != 0)
                || (old_capacity == 0 && (old_values != NULL || old_nodes != NULL))
                || (old_capacity > 0 && (old_values == NULL || old_nodes == NULL))) {
                return 0;
            }
            if (old_capacity > 0 && required < old_capacity - required) {
                return 1;
            }
            int next_capacity = old_capacity == 0 ? 128 : old_capacity;
            while (required >= next_capacity - required) {
                if (next_capacity > INT_MAX / 2) {
                    return 0;
                }
                next_capacity *= 2;
            }
            unsigned long capacity = (unsigned long) next_capacity;
            if (capacity > ULONG_MAX / (unsigned long) sizeof(void*)
                || capacity > ULONG_MAX / (unsigned long) sizeof(javan_allocation_node*)) {
                return 0;
            }
            void** next_values = (void**) javan_raw_calloc_retry(capacity * (unsigned long) sizeof(void*));
            if (next_values == NULL) {
                return 0;
            }
            javan_allocation_node** next_nodes = (javan_allocation_node**) javan_raw_calloc_retry(
                capacity * (unsigned long) sizeof(javan_allocation_node*)
            );
            if (next_nodes == NULL) {
                free(next_values);
                return 0;
            }
            for (int index = 0; index < old_capacity; index++) {
                if (old_values != NULL && old_values[index] != NULL && old_nodes[index] != NULL) {
                    javan_allocation_registry_reinsert(next_values, next_nodes, next_capacity, old_values[index], old_nodes[index]);
                }
            }
            free(old_values);
            free(old_nodes);
            javan_allocation_index.values = next_values;
            javan_allocation_index.nodes = next_nodes;
            javan_allocation_index.capacity = next_capacity;
            return 1;
        }

        static void javan_allocation_registry_put(void* value, javan_allocation_node* node) {
            if (value == NULL || node == NULL) {
                return;
            }
            int index = javan_registry_slot(javan_allocation_index.values, javan_allocation_index.capacity, value);
            if (javan_allocation_index.values[index] == NULL) {
                javan_allocation_index.length++;
            }
            javan_allocation_index.values[index] = value;
            javan_allocation_index.nodes[index] = node;
        }

        static void javan_allocation_registry_remove(void* value) {
            if (value == NULL || javan_allocation_index.capacity <= 0) {
                return;
            }
            int index = javan_registry_slot(javan_allocation_index.values, javan_allocation_index.capacity, value);
            if (javan_allocation_index.values[index] != value) {
                return;
            }
            javan_allocation_index.values[index] = NULL;
            javan_allocation_index.nodes[index] = NULL;
            javan_allocation_index.length--;
            int next = (index + 1) & (javan_allocation_index.capacity - 1);
            while (javan_allocation_index.values[next] != NULL) {
                void* moved_value = javan_allocation_index.values[next];
                javan_allocation_node* moved_node = javan_allocation_index.nodes[next];
                javan_allocation_index.values[next] = NULL;
                javan_allocation_index.nodes[next] = NULL;
                javan_allocation_index.length--;
                javan_allocation_registry_reinsert(
                    javan_allocation_index.values,
                    javan_allocation_index.nodes,
                    javan_allocation_index.capacity,
                    moved_value,
                    moved_node
                );
                javan_allocation_index.length++;
                next = (next + 1) & (javan_allocation_index.capacity - 1);
            }
        }

        static javan_allocation_node* javan_allocation_registry_lookup(void* value) {
            if (value == NULL || javan_allocation_index.capacity <= 0) {
                return NULL;
            }
            int index = javan_registry_slot(javan_allocation_index.values, javan_allocation_index.capacity, value);
            if (javan_allocation_index.values[index] != value) {
                return NULL;
            }
            return javan_allocation_index.nodes[index];
        }
        """;

    private static final String SOURCE_HEAP_TAIL_C = """
        static void javan_object_registry_reinsert(void** values, int* type_ids, int capacity, void* value, int type_id) {
            int index = javan_registry_slot(values, capacity, value);
            values[index] = value;
            type_ids[index] = type_id;
        }

        static void javan_object_registry_ensure_capacity(int required) {
            if ((required * 2) < javan_objects.capacity) {
                return;
            }
            int old_capacity = javan_objects.capacity;
            void** old_values = javan_objects.values;
            int* old_type_ids = javan_objects.type_ids;
            int next_capacity = old_capacity <= 0 ? 128 : old_capacity * 2;
            while ((required * 2) >= next_capacity) {
                next_capacity *= 2;
            }
            void** next_values = (void**) javan_raw_calloc_retry((unsigned long) next_capacity * sizeof(void*));
            if (next_values == NULL) {
                javan_panic("out of memory");
            }
            int* next_type_ids = (int*) javan_raw_calloc_retry((unsigned long) next_capacity * sizeof(int));
            if (next_type_ids == NULL) {
                free(next_values);
                javan_panic("out of memory");
            }
            for (int index = 0; index < old_capacity; index++) {
                if (old_values != NULL && old_values[index] != NULL) {
                    javan_object_registry_reinsert(next_values, next_type_ids, next_capacity, old_values[index], old_type_ids[index]);
                }
            }
            free(old_values);
            free(old_type_ids);
            javan_objects.values = next_values;
            javan_objects.type_ids = next_type_ids;
            javan_objects.capacity = next_capacity;
        }

        static void javan_object_registry_cleanup(void) {
            free(javan_objects.values);
            free(javan_objects.type_ids);
            javan_objects.values = NULL;
            javan_objects.type_ids = NULL;
            javan_objects.length = 0;
            javan_objects.capacity = 0;
        }

        static void javan_object_registry_remove(void* value) {
            if (value == NULL || javan_objects.capacity <= 0) {
                return;
            }
            int index = javan_registry_slot(javan_objects.values, javan_objects.capacity, value);
            if (javan_objects.values[index] != value) {
                return;
            }
            javan_objects.values[index] = NULL;
            javan_objects.type_ids[index] = 0;
            javan_objects.length--;
            int next = (index + 1) & (javan_objects.capacity - 1);
            while (javan_objects.values[next] != NULL) {
                void* moved_value = javan_objects.values[next];
                int moved_type_id = javan_objects.type_ids[next];
                javan_objects.values[next] = NULL;
                javan_objects.type_ids[next] = 0;
                javan_objects.length--;
                javan_object_registry_reinsert(javan_objects.values, javan_objects.type_ids, javan_objects.capacity, moved_value, moved_type_id);
                javan_objects.length++;
                next = (next + 1) & (javan_objects.capacity - 1);
            }
        }

        void javan_register_object(void* value, int type_id) {
            javan_runtime_lock_enter();
            if (value == NULL || type_id == 0) {
                javan_runtime_lock_leave();
                return;
            }
            javan_object_registry_ensure_capacity(javan_objects.length + 1);
            javan_update_allocation_metadata(value, JAVAN_HEAP_KIND_OBJECT, type_id);
            int index = javan_registry_slot(javan_objects.values, javan_objects.capacity, value);
            if (javan_objects.values[index] == NULL) {
                javan_objects.length++;
            }
            javan_objects.values[index] = value;
            javan_objects.type_ids[index] = type_id;
            javan_runtime_lock_leave();
        }

        static int javan_registered_type_id_locked(void* value) {
            if (value == NULL || javan_objects.capacity <= 0) {
                return 0;
            }
            int index = javan_registry_slot(javan_objects.values, javan_objects.capacity, value);
            return javan_objects.values[index] == value ? javan_objects.type_ids[index] : 0;
        }

        static int javan_registered_type_id(void* value) {
            javan_runtime_lock_enter();
            int result = javan_registered_type_id_locked(value);
            javan_runtime_lock_leave();
            return result;
        }

        int javan_object_registered_type_id(void* value) {
            return javan_registered_type_id(value);
        }

        int javan_object_non_null(void* value) {
            return value != NULL;
        }

        int javan_object_builtin_instance_of(void* value, int target) {
            if (value == NULL) {
                return 0;
            }
            javan_allocation_metadata snapshot;
            if (javan_find_allocation(value, &snapshot) == 0) {
                return 0;
            }
            if (target == JAVAN_BUILTIN_INSTANCEOF_COLLECTION) {
                return snapshot.runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_LIST;
            }
            if (target == JAVAN_BUILTIN_INSTANCEOF_MAP) {
                return snapshot.runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_MAP;
            }
            if (target == JAVAN_BUILTIN_INSTANCEOF_MAP_ENTRY) {
                return snapshot.runtime_kind == JAVAN_RUNTIME_KIND_MAP_ENTRY;
            }
            if (target == JAVAN_BUILTIN_INSTANCEOF_OBJECT_ARRAY) {
                return snapshot.kind == JAVAN_HEAP_KIND_ARRAY && snapshot.type_id == JAVAN_ARRAY_KIND_OBJECT;
            }
            if (target == JAVAN_BUILTIN_INSTANCEOF_INT_ARRAY) {
                return snapshot.kind == JAVAN_HEAP_KIND_ARRAY && snapshot.type_id == JAVAN_ARRAY_KIND_INT;
            }
            if (target == JAVAN_BUILTIN_INSTANCEOF_LONG_ARRAY) {
                return snapshot.kind == JAVAN_HEAP_KIND_ARRAY && snapshot.type_id == JAVAN_ARRAY_KIND_LONG;
            }
            if (target == JAVAN_BUILTIN_INSTANCEOF_FLOAT_ARRAY) {
                return snapshot.kind == JAVAN_HEAP_KIND_ARRAY && snapshot.type_id == JAVAN_ARRAY_KIND_FLOAT;
            }
            if (target == JAVAN_BUILTIN_INSTANCEOF_DOUBLE_ARRAY) {
                return snapshot.kind == JAVAN_HEAP_KIND_ARRAY && snapshot.type_id == JAVAN_ARRAY_KIND_DOUBLE;
            }
            if (target == JAVAN_BUILTIN_INSTANCEOF_BYTE_ARRAY) {
                return snapshot.kind == JAVAN_HEAP_KIND_ARRAY && snapshot.type_id == JAVAN_ARRAY_KIND_BYTE;
            }
            if (target == JAVAN_BUILTIN_INSTANCEOF_BOOLEAN_ARRAY) {
                return snapshot.kind == JAVAN_HEAP_KIND_ARRAY && snapshot.type_id == JAVAN_ARRAY_KIND_BOOLEAN;
            }
            if (target == JAVAN_BUILTIN_INSTANCEOF_SHORT_ARRAY) {
                return snapshot.kind == JAVAN_HEAP_KIND_ARRAY && snapshot.type_id == JAVAN_ARRAY_KIND_SHORT;
            }
            if (target == JAVAN_BUILTIN_INSTANCEOF_CHAR_ARRAY) {
                return snapshot.kind == JAVAN_HEAP_KIND_ARRAY && snapshot.type_id == JAVAN_ARRAY_KIND_CHAR;
            }
            javan_panic("unsupported builtin instanceof target");
            return 0;
        }

        int javan_object_type_in(void* value, int count, ...) {
            if (value == NULL || count <= 0) {
                return 0;
            }
            int type_id = javan_registered_type_id(value);
            if (type_id == 0) {
                return 0;
            }
            va_list arguments;
            va_start(arguments, count);
            for (int index = 0; index < count; index++) {
                int accepted = va_arg(arguments, int);
                if (type_id == accepted) {
                    va_end(arguments);
                    return 1;
                }
            }
            va_end(arguments);
            return 0;
        }

        typedef struct {
            int value;
        } javan_boxed_int;

        typedef struct {
            long long value;
        } javan_boxed_long;

        typedef struct {
            float value;
        } javan_boxed_float;

        typedef struct {
            double value;
        } javan_boxed_double;

        typedef struct {
            int value;
        } javan_boxed_boolean;

        typedef struct {
            int value;
        } javan_boxed_byte;

        typedef struct {
            int value;
        } javan_boxed_short;

        typedef struct {
            int value;
        } javan_boxed_character;

        typedef struct {
            long long millis;
        } javan_file_time;

        typedef struct {
            long long seconds;
            int nanos;
            int exact_millis;
            long long millis;
        } javan_duration;

        typedef struct {
            int inheritable;
        } javan_thread_local;

        typedef struct {
            const char* pending_throwable_type;
            void* pending_throwable_object;
            void* pending_throwable_message;
            void* pending_throwable_cause;
            const char* pending_throwable_class;
            const char* pending_throwable_method;
            const char* pending_throwable_file;
            int pending_throwable_line;
            int pending_throwable_bytecode_offset;
            const char* pending_throwable_source_line;
        } javan_throwable_state;

        typedef struct {
            const char* throwable_type;
            void* throwable_message;
            void* throwable_cause;
            const char* throwable_class;
            const char* throwable_method;
            const char* throwable_file;
            int throwable_line;
            int throwable_bytecode_offset;
            const char* throwable_source_line;
        } javan_caught_throwable;

        typedef struct javan_thread {
            int interrupted;
            int started;
            int completed;
            int future_cancelled;
            int virtual_thread;
            int inherit_inheritable_thread_locals;
            int daemon;
            int priority;
            int park_permit;
            int schedule_mode;
            int scheduled_first_run_started;
            int native_task;
            long long id;
            char* name;
            long long scheduled_initial_delay_nanos;
            long long scheduled_period_nanos;
            #if defined(_WIN32)
            void* native_handle;
            CONDITION_VARIABLE native_completion_cond;
            SRWLOCK native_completion_lock;
            int native_completion_signaled;
            #else
            pthread_mutex_t native_completion_mutex;
            pthread_cond_t native_completion_cond;
            int native_completion_signaled;
            int native_sync_initialized;
            #endif
            javan_throwable_state* throwable_state;
            void* target;
            void* scheduled_executor;
            void* thread_locals;
        } javan_thread;

        static long long javan_platform_thread_name_counter_value = 0;
        static long long javan_thread_id_counter_value = 1;

        static long long javan_thread_next_id(void) {
            long long next = 0;
            javan_runtime_lock_enter();
            next = javan_thread_id_counter_value;
            javan_thread_id_counter_value++;
            javan_runtime_lock_leave();
            return next;
        }

        static char* javan_thread_copy_default_platform_name(void) {
            char buffer[32];
            long long next = 0;
            javan_runtime_lock_enter();
            next = javan_platform_thread_name_counter_value;
            javan_platform_thread_name_counter_value++;
            javan_runtime_lock_leave();
            snprintf(buffer, sizeof(buffer), "Thread-%lld", next);
            buffer[sizeof(buffer) - 1] = '\\0';
            return (char*) javan_string_copy(buffer);
        }

        static char* javan_thread_copy_default_virtual_name(void) {
            return (char*) javan_string_copy("");
        }

        static void javan_thread_assign_name_text(javan_thread* thread, const char* value) {
            if (thread == NULL) {
                javan_panic("invalid Thread state");
            }
            thread->name = value == NULL
                ? javan_thread_copy_default_virtual_name()
                : (char*) javan_string_copy(value);
        }

        static javan_virtual_thread_name_state* javan_virtual_thread_name_state_checked(
            void* value,
            int expected_magic,
            const char* kind
        ) {
            if (value == NULL) {
                javan_panic(kind);
            }
            javan_virtual_thread_name_state* state = (javan_virtual_thread_name_state*) value;
            if (state->magic != expected_magic || (state->counter_mode != 0 && state->counter_mode != 1)) {
                javan_panic(kind);
            }
            return state;
        }

        static javan_virtual_thread_name_state* javan_virtual_thread_builder_checked(void* value) {
            return javan_virtual_thread_name_state_checked(value, JAVAN_VIRTUAL_THREAD_BUILDER_MAGIC, "unsupported virtual thread builder");
        }

        static javan_virtual_thread_name_state* javan_virtual_thread_factory_checked(void* value) {
            return javan_virtual_thread_name_state_checked(value, JAVAN_VIRTUAL_THREAD_FACTORY_MAGIC, "unsupported virtual thread factory");
        }

        static javan_virtual_thread_executor_state* javan_virtual_thread_executor_checked(void* value) {
            if (value == NULL) {
                javan_panic("unsupported virtual thread executor");
            }
            javan_virtual_thread_executor_state* state = (javan_virtual_thread_executor_state*) value;
            if (state->magic != JAVAN_VIRTUAL_THREAD_EXECUTOR_MAGIC || state->threads == NULL) {
                javan_panic("unsupported virtual thread executor");
            }
            return state;
        }

        static javan_scheduled_thread_pool_executor_state* javan_scheduled_thread_pool_executor_checked(void* value) {
            if (value == NULL) {
                javan_panic("unsupported scheduled thread pool executor");
            }
            void* attached = javan_generated_object_runtime_state(value, JAVAN_RUNTIME_KIND_SCHEDULED_THREAD_POOL_EXECUTOR);
            javan_scheduled_thread_pool_executor_state* state = (javan_scheduled_thread_pool_executor_state*) (attached == NULL ? value : attached);
            if (state->magic != JAVAN_SCHEDULED_THREAD_POOL_EXECUTOR_MAGIC || state->core_pool_size < 0) {
                javan_panic("unsupported scheduled thread pool executor");
            }
            return state;
        }

        static javan_atomic_long_state* javan_atomic_long_checked(void* value) {
            if (value == NULL) {
                javan_panic("unsupported atomic long");
            }
            void* attached = javan_generated_object_runtime_state(value, JAVAN_RUNTIME_KIND_ATOMIC_LONG);
            javan_atomic_long_state* state = (javan_atomic_long_state*) (attached == NULL ? value : attached);
            if (state->magic != JAVAN_ATOMIC_LONG_MAGIC) {
                javan_panic("unsupported atomic long");
            }
            return state;
        }

        static javan_atomic_integer_state* javan_atomic_integer_checked(void* value) {
            if (value == NULL) {
                javan_panic("unsupported atomic integer");
            }
            void* attached = javan_generated_object_runtime_state(value, JAVAN_RUNTIME_KIND_ATOMIC_INTEGER);
            javan_atomic_integer_state* state = (javan_atomic_integer_state*) (attached == NULL ? value : attached);
            if (state->magic != JAVAN_ATOMIC_INTEGER_MAGIC) {
                javan_panic("unsupported atomic integer");
            }
            return state;
        }

        static javan_atomic_boolean_state* javan_atomic_boolean_checked(void* value) {
            if (value == NULL) {
                javan_panic("unsupported atomic boolean");
            }
            void* attached = javan_generated_object_runtime_state(value, JAVAN_RUNTIME_KIND_ATOMIC_BOOLEAN);
            javan_atomic_boolean_state* state = (javan_atomic_boolean_state*) (attached == NULL ? value : attached);
            if (state->magic != JAVAN_ATOMIC_BOOLEAN_MAGIC || (state->value != 0 && state->value != 1)) {
                javan_panic("unsupported atomic boolean");
            }
            return state;
        }

        static javan_atomic_reference_state* javan_atomic_reference_checked(void* value) {
            if (value == NULL) {
                javan_panic("unsupported atomic reference");
            }
            void* attached = javan_generated_object_runtime_state(value, JAVAN_RUNTIME_KIND_ATOMIC_REFERENCE);
            javan_atomic_reference_state* state = (javan_atomic_reference_state*) (attached == NULL ? value : attached);
            if (state->magic != JAVAN_ATOMIC_REFERENCE_MAGIC) {
                javan_panic("unsupported atomic reference");
            }
            return state;
        }

        """;

    private static final String SOURCE_HEAP_ALLOC_CLASSES = """
        static unsigned long javan_runtime_class_name_hash(const char* binary_name) {
            unsigned long hash = 2166136261UL;
            for (const unsigned char* current = (const unsigned char*) binary_name; *current != '\\0'; current++) {
                hash ^= (unsigned long) *current;
                hash *= 16777619UL;
            }
            return hash;
        }

        static int javan_runtime_class_name_slot(
            javan_runtime_class_state** names,
            int capacity,
            const char* binary_name
        ) {
            int index = (int) (javan_runtime_class_name_hash(binary_name) & (unsigned long) (capacity - 1));
            while (names[index] != NULL && strcmp(names[index]->binary_name, binary_name) != 0) {
                index = (index + 1) & (capacity - 1);
            }
            return index;
        }

        static int javan_runtime_class_pointer_slot(
            javan_runtime_class_state** pointers,
            int capacity,
            void* value
        ) {
            int index = (int) (javan_registry_hash(value) & (unsigned long) (capacity - 1));
            while (pointers[index] != NULL && pointers[index] != value) {
                index = (index + 1) & (capacity - 1);
            }
            return index;
        }

        static javan_runtime_class_state* javan_runtime_class_registry_lookup_name_unlocked(const char* binary_name) {
            if (javan_runtime_lock_depth_value <= 0) {
                javan_panic("runtime class registry lookup requires runtime lock");
            }
            if (binary_name == NULL || javan_runtime_classes.capacity <= 0) {
                return NULL;
            }
            int index = javan_runtime_class_name_slot(
                javan_runtime_classes.names,
                javan_runtime_classes.capacity,
                binary_name
            );
            return javan_runtime_classes.names[index];
        }

        static javan_runtime_class_state* javan_runtime_class_registry_lookup_pointer_unlocked(void* value) {
            if (javan_runtime_lock_depth_value <= 0) {
                javan_panic("runtime class registry lookup requires runtime lock");
            }
            if (value == NULL || javan_runtime_classes.capacity <= 0) {
                return NULL;
            }
            int index = javan_runtime_class_pointer_slot(
                javan_runtime_classes.pointers,
                javan_runtime_classes.capacity,
                value
            );
            return javan_runtime_classes.pointers[index] == value ? javan_runtime_classes.pointers[index] : NULL;
        }

        static void javan_runtime_class_registry_reinsert(
            javan_runtime_class_state** names,
            javan_runtime_class_state** pointers,
            int capacity,
            javan_runtime_class_state* state
        ) {
            names[javan_runtime_class_name_slot(names, capacity, state->binary_name)] = state;
            pointers[javan_runtime_class_pointer_slot(pointers, capacity, (void*) state)] = state;
        }

        static int javan_runtime_class_registry_ensure_capacity(int required) {
            if (javan_runtime_lock_depth_value <= 0) {
                javan_panic("runtime class registry mutation requires runtime lock");
            }
            if (required <= 0 || required > INT_MAX / 2) {
                return 0;
            }
            int old_capacity = javan_runtime_classes.capacity;
            if (old_capacity < 0
                || (old_capacity == 0 && (javan_runtime_classes.names != NULL
                    || javan_runtime_classes.pointers != NULL
                    || javan_runtime_classes.storage != NULL
                    || javan_runtime_classes.length != 0))
                || (old_capacity > 0 && (javan_runtime_classes.names == NULL
                    || javan_runtime_classes.pointers == NULL
                    || javan_runtime_classes.storage == NULL
                    || javan_runtime_classes.names != (javan_runtime_class_state**) javan_runtime_classes.storage
                    || javan_runtime_classes.pointers != javan_runtime_classes.names + old_capacity
                    || (old_capacity & (old_capacity - 1)) != 0
                    || javan_runtime_classes.length < 0
                    || javan_runtime_classes.length >= old_capacity
                    || javan_runtime_classes.length >= old_capacity - javan_runtime_classes.length))) {
                return 0;
            }
            if (old_capacity > 0 && required < old_capacity - required) {
                return 1;
            }
            int next_capacity = old_capacity == 0 ? 128 : old_capacity;
            while (required >= next_capacity - required) {
                if (next_capacity > INT_MAX / 2) {
                    return 0;
                }
                next_capacity *= 2;
            }
            unsigned long entries = (unsigned long) next_capacity;
            if (entries > ULONG_MAX / (2UL * (unsigned long) sizeof(javan_runtime_class_state*))) {
                return 0;
            }
            void* storage = javan_raw_calloc_retry(entries * 2UL * sizeof(javan_runtime_class_state*));
            if (storage == NULL) {
                return 0;
            }
            javan_runtime_class_state** names = (javan_runtime_class_state**) storage;
            javan_runtime_class_state** pointers = names + next_capacity;
            for (int index = 0; index < old_capacity; index++) {
                javan_runtime_class_state* state = javan_runtime_classes.names[index];
                if (state != NULL) {
                    javan_runtime_class_registry_reinsert(names, pointers, next_capacity, state);
                }
            }
            free(javan_runtime_classes.storage);
            javan_runtime_classes.names = names;
            javan_runtime_classes.pointers = pointers;
            javan_runtime_classes.storage = storage;
            javan_runtime_classes.capacity = next_capacity;
            return 1;
        }

        static int javan_runtime_class_valid_exact_type_id(int exact_type_id) {
            return exact_type_id >= 0
                || (exact_type_id <= JAVAN_TYPE_JAVA_LANG_INTEGER
                    && exact_type_id >= JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_LONG)
                || exact_type_id == JAVAN_CLASS_EXACT_NUMBER
                || (exact_type_id >= JAVAN_CLASS_EXACT_PRIMITIVE_VOID
                    && exact_type_id <= JAVAN_CLASS_EXACT_STRING);
        }

        static int javan_runtime_class_validate_metadata(
            const char* binary_name,
            int exact_type_id,
            int is_enum,
            int is_array,
            JavanTypeDescriptor* descriptor
        ) {
            int derived_array = binary_name[0] == '[' ? 1 : 0;
            if ((is_array != 0 ? 1 : 0) != derived_array
                || javan_runtime_class_valid_exact_type_id(exact_type_id) == 0) {
                javan_panic("conflicting runtime class metadata");
            }
            int requested_enum = is_enum != 0 ? 1 : 0;
            if ((derived_array != 0 || exact_type_id < 0) && requested_enum != 0) {
                javan_panic("conflicting runtime class metadata");
            }
            if (descriptor != NULL) {
                if (descriptor->name == NULL || strcmp(descriptor->name, binary_name) != 0) {
                    javan_panic("conflicting runtime class metadata");
                }
                int descriptor_enum = descriptor->is_enum != 0 ? 1 : 0;
                if (requested_enum != descriptor_enum) {
                    javan_panic("conflicting runtime class metadata");
                }
                return descriptor_enum;
            }
            return requested_enum;
        }

        static int javan_runtime_class_assignability_compare(const void* left, const void* right) {
            int left_value = *(const int*) left;
            int right_value = *(const int*) right;
            return left_value < right_value ? -1 : (left_value > right_value ? 1 : 0);
        }

        static int javan_runtime_class_state_valid_unlocked(javan_runtime_class_state* state) {
            if (javan_runtime_lock_depth_value <= 0) {
                javan_panic("runtime class registry validation requires runtime lock");
            }
            if (state == NULL
                || state->magic != JAVAN_RUNTIME_CLASS_MAGIC
                || state->binary_name == NULL
                || state->binary_name[0] == '\\0'
                || state->is_enum < 0
                || state->is_enum > 1
                || state->is_array < 0
                || state->is_array > 1
                || state->is_array != (state->binary_name[0] == '[' ? 1 : 0)
                || javan_runtime_class_valid_exact_type_id(state->exact_type_id) == 0
                || state->assignable_count < 0
                || (state->assignable_count > 0 && state->assignable_type_ids == NULL)) {
                return 0;
            }
            for (int index = 0; index < state->assignable_count; index++) {
                if (state->assignable_type_ids[index] <= 0
                    || (index > 0 && state->assignable_type_ids[index - 1] >= state->assignable_type_ids[index])) {
                    return 0;
                }
            }
            return 1;
        }

        static void javan_runtime_class_registry_validate_unlocked(void) {
            if (javan_runtime_lock_depth_value <= 0) {
                javan_panic("runtime class registry validation requires runtime lock");
            }
            if (javan_runtime_classes.capacity == 0) {
                if (javan_runtime_classes.names != NULL
                    || javan_runtime_classes.pointers != NULL
                    || javan_runtime_classes.storage != NULL
                    || javan_runtime_classes.length != 0) {
                    javan_panic("invalid runtime class registry");
                }
                return;
            }
            if (javan_runtime_classes.capacity < 0
                || (javan_runtime_classes.capacity & (javan_runtime_classes.capacity - 1)) != 0
                || javan_runtime_classes.names == NULL
                || javan_runtime_classes.pointers == NULL
                || javan_runtime_classes.storage == NULL
                || javan_runtime_classes.names != (javan_runtime_class_state**) javan_runtime_classes.storage
                || javan_runtime_classes.pointers != javan_runtime_classes.names + javan_runtime_classes.capacity
                || javan_runtime_classes.length < 0
                || javan_runtime_classes.length >= javan_runtime_classes.capacity
                || javan_runtime_classes.length >= javan_runtime_classes.capacity - javan_runtime_classes.length) {
                javan_panic("invalid runtime class registry");
            }
            int names = 0;
            int pointers = 0;
            for (int index = 0; index < javan_runtime_classes.capacity; index++) {
                javan_runtime_class_state* state = javan_runtime_classes.names[index];
                if (state == NULL) {
                    continue;
                }
                if (javan_runtime_class_state_valid_unlocked(state) == 0
                    || javan_runtime_class_registry_lookup_name_unlocked(state->binary_name) != state
                    || javan_runtime_class_registry_lookup_pointer_unlocked((void*) state) != state) {
                    javan_panic("invalid runtime class registry");
                }
                names++;
            }
            for (int index = 0; index < javan_runtime_classes.capacity; index++) {
                javan_runtime_class_state* state = javan_runtime_classes.pointers[index];
                if (state != NULL) {
                    if (javan_runtime_class_state_valid_unlocked(state) == 0
                        || javan_runtime_class_registry_lookup_name_unlocked(state->binary_name) != state) {
                        javan_panic("invalid runtime class registry");
                    }
                    pointers++;
                }
            }
            if (names != javan_runtime_classes.length || pointers != names) {
                javan_panic("invalid runtime class registry");
            }
        }

        static int javan_runtime_class_registry_contains(void* value) {
            javan_runtime_lock_enter();
            int result = javan_runtime_class_registry_lookup_pointer_unlocked(value) != NULL ? 1 : 0;
            javan_runtime_lock_leave();
            return result;
        }

        static void javan_runtime_class_registry_cleanup(void) {
            javan_runtime_lock_enter();
            for (int index = 0; index < javan_runtime_classes.capacity; index++) {
                javan_runtime_class_state* state = javan_runtime_classes.names[index];
                if (state != NULL) {
                    free((void*) state->binary_name);
                    free(state->assignable_type_ids);
                    free(state);
                }
            }
            free(javan_runtime_classes.storage);
            javan_runtime_classes.names = NULL;
            javan_runtime_classes.pointers = NULL;
            javan_runtime_classes.storage = NULL;
            javan_runtime_classes.length = 0;
            javan_runtime_classes.capacity = 0;
            javan_runtime_lock_leave();
        }

        static javan_runtime_class_state* javan_runtime_class_checked_unlocked(void* value) {
            javan_runtime_class_state* state = javan_runtime_class_registry_lookup_pointer_unlocked(value);
            if (javan_runtime_class_state_valid_unlocked(state) == 0
                || javan_runtime_class_registry_lookup_name_unlocked(state->binary_name) != state) {
                javan_panic("unsupported runtime class");
            }
            return state;
        }

        static javan_map_entry_state* javan_map_entry_checked(void* value) {
            if (value == NULL) {
                javan_panic("unsupported map entry");
            }
            javan_map_entry_state* state = (javan_map_entry_state*) value;
            if (state->magic != JAVAN_MAP_ENTRY_MAGIC) {
                javan_panic("unsupported map entry");
            }
            return state;
        }

        static void* javan_virtual_thread_name_state_new(int runtime_kind, int magic) {
            javan_virtual_thread_name_state* state = (javan_virtual_thread_name_state*) javan_alloc(sizeof(javan_virtual_thread_name_state));
            state->magic = magic;
            state->counter_mode = 0;
            state->closed = 0;
            state->inherit_inheritable_thread_locals = 1;
            state->next_counter = 0;
            state->fixed_name = NULL;
            state->counter_prefix = NULL;
            javan_update_runtime_allocation_kind((void*) state, runtime_kind);
            return state;
        }

        static void* javan_runtime_class_new(const char* binary_name) {
            return javan_runtime_class_literal(binary_name, 0, 0, 0, 0);
        }

        void* javan_runtime_class_literal(
            const char* binary_name,
            int exact_type_id,
            int is_enum,
            int is_array,
            int assignable_count,
            ...
        ) {
            if (binary_name == NULL || binary_name[0] == '\\0' || assignable_count < 0) {
                javan_panic("invalid runtime class name");
            }
            javan_runtime_lock_enter();
            javan_allocator_ensure_cleanup();
            JavanTypeDescriptor* descriptor = exact_type_id > 0 ? javan_type_descriptor_for(exact_type_id) : NULL;
            int derived_enum = javan_runtime_class_validate_metadata(
                binary_name, exact_type_id, is_enum, is_array, descriptor
            );
            javan_runtime_class_state* state = javan_runtime_class_registry_lookup_name_unlocked(binary_name);
            if (state != NULL) {
                if ((state->exact_type_id != 0 && exact_type_id != 0 && state->exact_type_id != exact_type_id)
                    || (descriptor != NULL && state->is_enum != derived_enum
                        && (state->is_enum != 0 || derived_enum == 0 || state->exact_type_id != 0))) {
                    javan_panic("conflicting runtime class metadata");
                }
                int requires_union = 0;
                va_list arguments;
                va_start(arguments, assignable_count);
                for (int index = 0; index < assignable_count; index++) {
                    int type_id = va_arg(arguments, int);
                    if (type_id <= 0) {
                        va_end(arguments);
                        javan_panic("invalid runtime class assignability");
                    }
                    int present = 0;
                    for (int assigned = 0; assigned < state->assignable_count; assigned++) {
                        if (state->assignable_type_ids[assigned] == type_id) {
                            present = 1;
                            break;
                        }
                    }
                    requires_union = requires_union != 0 || present == 0 ? 1 : 0;
                }
                va_end(arguments);
                int next_exact_type_id = state->exact_type_id == 0 ? exact_type_id : state->exact_type_id;
                int next_is_enum = state->is_enum != 0 || derived_enum != 0 ? 1 : 0;
                if (requires_union == 0) {
                    state->exact_type_id = next_exact_type_id;
                    state->is_enum = next_is_enum;
                    javan_runtime_lock_leave();
                    return (void*) state;
                }
            }
            int* incoming = NULL;
            int incoming_count = 0;
            if (assignable_count > 0) {
                if ((unsigned long) assignable_count > ULONG_MAX / sizeof(int)) {
                    javan_panic("invalid runtime class assignability");
                }
                incoming = (int*) javan_raw_calloc_retry((unsigned long) assignable_count * sizeof(int));
                if (incoming == NULL) {
                    javan_panic("out of memory");
                }
                va_list arguments;
                va_start(arguments, assignable_count);
                for (int index = 0; index < assignable_count; index++) {
                    incoming[index] = va_arg(arguments, int);
                    if (incoming[index] <= 0) {
                        va_end(arguments);
                        free(incoming);
                        javan_panic("invalid runtime class assignability");
                    }
                }
                va_end(arguments);
                qsort(incoming, (size_t) assignable_count, sizeof(int), javan_runtime_class_assignability_compare);
                for (int index = 0; index < assignable_count; index++) {
                    if (index == 0 || incoming[index] != incoming[index - 1]) {
                        incoming[incoming_count++] = incoming[index];
                    }
                }
            }
            if (state != NULL) {
                if (state->assignable_count > INT_MAX - incoming_count) {
                    free(incoming);
                    javan_panic("invalid runtime class assignability");
                }
                int merged_capacity = state->assignable_count + incoming_count;
                int* merged = NULL;
                int merged_count = 0;
                if (merged_capacity > 0) {
                    if ((unsigned long) merged_capacity > ULONG_MAX / sizeof(int)) {
                        free(incoming);
                        javan_panic("invalid runtime class assignability");
                    }
                    merged = (int*) javan_raw_calloc_retry((unsigned long) merged_capacity * sizeof(int));
                    if (merged == NULL) {
                        free(incoming);
                        javan_panic("out of memory");
                    }
                    int existing_index = 0;
                    int incoming_index = 0;
                    while (existing_index < state->assignable_count || incoming_index < incoming_count) {
                        int candidate;
                        if (incoming_index >= incoming_count
                            || (existing_index < state->assignable_count
                                && state->assignable_type_ids[existing_index] < incoming[incoming_index])) {
                            candidate = state->assignable_type_ids[existing_index++];
                        } else if (existing_index >= state->assignable_count
                            || incoming[incoming_index] < state->assignable_type_ids[existing_index]) {
                            candidate = incoming[incoming_index++];
                        } else {
                            candidate = state->assignable_type_ids[existing_index];
                            existing_index++;
                            incoming_index++;
                        }
                        if (merged_count == 0 || merged[merged_count - 1] != candidate) {
                            merged[merged_count++] = candidate;
                        }
                    }
                }
                free(incoming);
                int next_exact_type_id = state->exact_type_id == 0 ? exact_type_id : state->exact_type_id;
                int next_is_enum = state->is_enum != 0 || derived_enum != 0 ? 1 : 0;
                if (state->exact_type_id != next_exact_type_id
                    || state->is_enum != next_is_enum
                    || state->assignable_count != merged_count) {
                    int* previous = state->assignable_type_ids;
                    state->exact_type_id = next_exact_type_id;
                    state->is_enum = next_is_enum;
                    state->assignable_type_ids = merged;
                    state->assignable_count = merged_count;
                    free(previous);
                } else {
                    free(merged);
                }
                javan_runtime_lock_leave();
                return (void*) state;
            }
            unsigned long binary_name_length = (unsigned long) strlen(binary_name) + 1UL;
            if (binary_name_length == 0
                || binary_name_length > ULONG_MAX - sizeof(javan_runtime_class_state)
                || (unsigned long) incoming_count > ULONG_MAX / sizeof(int)
                || ((unsigned long) incoming_count * sizeof(int))
                    > ULONG_MAX - sizeof(javan_runtime_class_state) - binary_name_length) {
                free(incoming);
                javan_panic("invalid runtime class metadata");
            }
            javan_runtime_class_state* next = (javan_runtime_class_state*) javan_raw_calloc_retry(sizeof(javan_runtime_class_state));
            char* copied_binary_name = next == NULL ? NULL : (char*) javan_raw_calloc_retry(binary_name_length);
            if (next == NULL || copied_binary_name == NULL) {
                free(next);
                free(copied_binary_name);
                free(incoming);
                javan_panic("out of memory");
            }
            if (javan_runtime_class_registry_ensure_capacity(javan_runtime_classes.length + 1) == 0) {
                free(next);
                free(copied_binary_name);
                free(incoming);
                javan_panic("out of memory");
            }
            memcpy(copied_binary_name, binary_name, binary_name_length);
            next->magic = JAVAN_RUNTIME_CLASS_MAGIC;
            next->exact_type_id = exact_type_id;
            next->is_enum = derived_enum;
            next->is_array = binary_name[0] == '[' ? 1 : 0;
            next->assignable_count = incoming_count;
            next->assignable_type_ids = incoming;
            next->binary_name = copied_binary_name;
            javan_runtime_class_registry_reinsert(
                javan_runtime_classes.names,
                javan_runtime_classes.pointers,
                javan_runtime_classes.capacity,
                next
            );
            javan_runtime_classes.length++;
            javan_runtime_lock_leave();
            return (void*) next;
        }

        static int javan_runtime_class_primitive_descriptor_char(int exact_type_id) {
            switch (exact_type_id) {
                case JAVAN_CLASS_EXACT_PRIMITIVE_BOOLEAN:
                    return 'Z';
                case JAVAN_CLASS_EXACT_PRIMITIVE_BYTE:
                    return 'B';
                case JAVAN_CLASS_EXACT_PRIMITIVE_SHORT:
                    return 'S';
                case JAVAN_CLASS_EXACT_PRIMITIVE_CHAR:
                    return 'C';
                case JAVAN_CLASS_EXACT_PRIMITIVE_INT:
                    return 'I';
                case JAVAN_CLASS_EXACT_PRIMITIVE_LONG:
                    return 'J';
                case JAVAN_CLASS_EXACT_PRIMITIVE_FLOAT:
                    return 'F';
                case JAVAN_CLASS_EXACT_PRIMITIVE_DOUBLE:
                    return 'D';
                case JAVAN_CLASS_EXACT_PRIMITIVE_VOID:
                    return 'V';
                default:
                    return 0;
            }
        }

        static const char* javan_runtime_class_primitive_array_binary_name(int exact_type_id) {
            switch (exact_type_id) {
                case JAVAN_CLASS_EXACT_PRIMITIVE_BOOLEAN:
                    return "[Z";
                case JAVAN_CLASS_EXACT_PRIMITIVE_BYTE:
                    return "[B";
                case JAVAN_CLASS_EXACT_PRIMITIVE_SHORT:
                    return "[S";
                case JAVAN_CLASS_EXACT_PRIMITIVE_CHAR:
                    return "[C";
                case JAVAN_CLASS_EXACT_PRIMITIVE_INT:
                    return "[I";
                case JAVAN_CLASS_EXACT_PRIMITIVE_LONG:
                    return "[J";
                case JAVAN_CLASS_EXACT_PRIMITIVE_FLOAT:
                    return "[F";
                case JAVAN_CLASS_EXACT_PRIMITIVE_DOUBLE:
                    return "[D";
                default:
                    return NULL;
            }
        }

        static int javan_runtime_class_is_primitive_exact_type_id(int exact_type_id) {
            switch (exact_type_id) {
                case JAVAN_CLASS_EXACT_PRIMITIVE_BOOLEAN:
                case JAVAN_CLASS_EXACT_PRIMITIVE_BYTE:
                case JAVAN_CLASS_EXACT_PRIMITIVE_SHORT:
                case JAVAN_CLASS_EXACT_PRIMITIVE_CHAR:
                case JAVAN_CLASS_EXACT_PRIMITIVE_INT:
                case JAVAN_CLASS_EXACT_PRIMITIVE_LONG:
                case JAVAN_CLASS_EXACT_PRIMITIVE_FLOAT:
                case JAVAN_CLASS_EXACT_PRIMITIVE_DOUBLE:
                case JAVAN_CLASS_EXACT_PRIMITIVE_VOID:
                    return 1;
                default:
                    return 0;
            }
        }

        static int javan_runtime_class_known_exact_type_id(const char* binary_name) {
            if (strcmp(binary_name, "java.lang.String") == 0) {
                return JAVAN_CLASS_EXACT_STRING;
            }
            if (strcmp(binary_name, "java.lang.Object") == 0) {
                return JAVAN_CLASS_EXACT_OBJECT;
            }
            if (strcmp(binary_name, "java.lang.Number") == 0) {
                return JAVAN_CLASS_EXACT_NUMBER;
            }
            if (strcmp(binary_name, "java.lang.Class") == 0) {
                return JAVAN_CLASS_EXACT_CLASS;
            }
            if (strcmp(binary_name, "java.lang.ClassLoader") == 0) {
                return JAVAN_CLASS_EXACT_CLASS_LOADER;
            }
            if (strcmp(binary_name, "java.util.ArrayList") == 0) {
                return JAVAN_CLASS_EXACT_ARRAY_LIST;
            }
            if (strcmp(binary_name, "java.util.HashMap") == 0) {
                return JAVAN_CLASS_EXACT_HASH_MAP;
            }
            const unsigned long platform_count = sizeof(javan_platform_class_entries) / sizeof(javan_platform_class_entries[0]);
            for (unsigned long index = 0; index < platform_count; index++) {
                if (strcmp(binary_name, javan_platform_class_entries[index].binary_name) == 0) {
                    return javan_platform_class_entries[index].type_id;
                }
            }
            if (strcmp(binary_name, "boolean") == 0) {
                return JAVAN_CLASS_EXACT_PRIMITIVE_BOOLEAN;
            }
            if (strcmp(binary_name, "byte") == 0) {
                return JAVAN_CLASS_EXACT_PRIMITIVE_BYTE;
            }
            if (strcmp(binary_name, "short") == 0) {
                return JAVAN_CLASS_EXACT_PRIMITIVE_SHORT;
            }
            if (strcmp(binary_name, "char") == 0) {
                return JAVAN_CLASS_EXACT_PRIMITIVE_CHAR;
            }
            if (strcmp(binary_name, "int") == 0) {
                return JAVAN_CLASS_EXACT_PRIMITIVE_INT;
            }
            if (strcmp(binary_name, "long") == 0) {
                return JAVAN_CLASS_EXACT_PRIMITIVE_LONG;
            }
            if (strcmp(binary_name, "float") == 0) {
                return JAVAN_CLASS_EXACT_PRIMITIVE_FLOAT;
            }
            if (strcmp(binary_name, "double") == 0) {
                return JAVAN_CLASS_EXACT_PRIMITIVE_DOUBLE;
            }
            if (strcmp(binary_name, "void") == 0) {
                return JAVAN_CLASS_EXACT_PRIMITIVE_VOID;
            }
            return 0;
        }

        static int javan_runtime_class_type_id_for_binary_name(const char* binary_name) {
            for (int index = 0; index < javan_type_descriptor_count_value; index++) {
                JavanTypeDescriptor* descriptor = &javan_type_descriptors_value[index];
                if (descriptor->name != NULL && strcmp(descriptor->name, binary_name) == 0) {
                    return descriptor->type_id;
                }
            }
            return 0;
        }

        void* javan_runtime_class_for_name_known(void* name_value, int bootstrap_only) {
            if (name_value == NULL) {
                return NULL;
            }
            void* name_root = name_value;
            void** roots[] = {(void**) &name_root};
            javan_root_frame_push(roots, 1);
            unsigned long binary_name_length = (unsigned long) strlen((const char*) name_root) + 1UL;
            char* binary_name = (char*) javan_raw_calloc_retry(binary_name_length);
            if (binary_name == NULL) {
                javan_panic("out of memory");
            }
            memcpy(binary_name, (const char*) name_root, binary_name_length);
            void* result = NULL;
            int exact_type_id = javan_runtime_class_known_exact_type_id(binary_name);
            if (exact_type_id != 0
                && !(exact_type_id <= JAVAN_CLASS_EXACT_PRIMITIVE_BOOLEAN
                    && exact_type_id >= JAVAN_CLASS_EXACT_PRIMITIVE_VOID)) {
                result = javan_runtime_class_literal(binary_name, exact_type_id, 0, 0, 0);
                goto complete;
            }
            int dimensions = 0;
            while (binary_name[dimensions] == '[') {
                dimensions++;
            }
            if (dimensions == 0) {
                goto complete;
            }
            const char* component = binary_name + dimensions;
            if (component[0] != '\\0' && component[1] == '\\0' && strchr("ZBSCIJFD", component[0]) != NULL) {
                result = javan_runtime_class_literal(binary_name, 0, 0, 1, 0);
                goto complete;
            }
            unsigned long component_length = (unsigned long) strlen(component);
            if (component[0] != 'L' || component_length < 3UL || component[component_length - 1UL] != ';') {
                goto complete;
            }
            unsigned long base_length = component_length - 2UL;
            char* base_name = (char*) javan_raw_calloc_retry(base_length + 1UL);
            if (base_name == NULL) {
                javan_panic("out of memory");
            }
            memcpy(base_name, component + 1, base_length);
            base_name[base_length] = '\\0';
            int base_exact_type_id = javan_runtime_class_known_exact_type_id(base_name);
            int base_type_id = bootstrap_only ? 0 : javan_runtime_class_type_id_for_binary_name(base_name);
            free(base_name);
            if (base_exact_type_id == 0 && base_type_id == 0) {
                goto complete;
            }
            result = javan_runtime_class_literal(binary_name, 0, 0, 1, 0);
        complete:
            free(binary_name);
            javan_root_frame_pop(roots);
            return result;
        }

        static void* javan_runtime_class_from_binary_name(const char* binary_name) {
            int exact_type_id = javan_runtime_class_known_exact_type_id(binary_name);
            if (exact_type_id != 0) {
                return javan_runtime_class_literal(binary_name, exact_type_id, 0, binary_name[0] == '[' ? 1 : 0, 0);
            }
            int type_id = javan_runtime_class_type_id_for_binary_name(binary_name);
            if (type_id != 0) {
                JavanTypeDescriptor* descriptor = javan_type_descriptor_for(type_id);
                if (descriptor != NULL) {
                    return javan_runtime_class_literal(binary_name, type_id, descriptor->is_enum, 0, 1, type_id);
                }
            }
            return javan_runtime_class_literal(binary_name, 0, 0, binary_name[0] == '[' ? 1 : 0, 0);
        }

        static void* javan_runtime_class_component_type_from_binary_name(const char* binary_name) {
            if (binary_name == NULL || binary_name[0] != '[') {
                return NULL;
            }
            const char* component_descriptor = binary_name + 1;
            if (component_descriptor[0] == '[') {
                return javan_runtime_class_from_binary_name(component_descriptor);
            }
            if (component_descriptor[0] == 'L') {
                unsigned long descriptor_length = (unsigned long) strlen(component_descriptor);
                if (descriptor_length < 2UL || component_descriptor[descriptor_length - 1UL] != ';') {
                    javan_panic("unsupported array class metadata");
                }
                unsigned long binary_length = descriptor_length - 2UL;
                char* component_binary_name = (char*) javan_raw_calloc_retry(binary_length + 1UL);
                if (component_binary_name == NULL) {
                    javan_panic("out of memory");
                }
                memcpy(component_binary_name, component_descriptor + 1, binary_length);
                component_binary_name[binary_length] = '\\0';
                void* result = javan_runtime_class_from_binary_name(component_binary_name);
                free(component_binary_name);
                return result;
            }
            switch (component_descriptor[0]) {
                case 'Z':
                    return javan_runtime_class_literal("boolean", JAVAN_CLASS_EXACT_PRIMITIVE_BOOLEAN, 0, 0, 0);
                case 'B':
                    return javan_runtime_class_literal("byte", JAVAN_CLASS_EXACT_PRIMITIVE_BYTE, 0, 0, 0);
                case 'S':
                    return javan_runtime_class_literal("short", JAVAN_CLASS_EXACT_PRIMITIVE_SHORT, 0, 0, 0);
                case 'C':
                    return javan_runtime_class_literal("char", JAVAN_CLASS_EXACT_PRIMITIVE_CHAR, 0, 0, 0);
                case 'I':
                    return javan_runtime_class_literal("int", JAVAN_CLASS_EXACT_PRIMITIVE_INT, 0, 0, 0);
                case 'J':
                    return javan_runtime_class_literal("long", JAVAN_CLASS_EXACT_PRIMITIVE_LONG, 0, 0, 0);
                case 'F':
                    return javan_runtime_class_literal("float", JAVAN_CLASS_EXACT_PRIMITIVE_FLOAT, 0, 0, 0);
                case 'D':
                    return javan_runtime_class_literal("double", JAVAN_CLASS_EXACT_PRIMITIVE_DOUBLE, 0, 0, 0);
                default:
                    javan_panic("unsupported array class metadata");
                    return NULL;
            }
        }

        void* javan_virtual_thread_builder_new(void) {
            return javan_virtual_thread_name_state_new(
                JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_BUILDER,
                JAVAN_VIRTUAL_THREAD_BUILDER_MAGIC
            );
        }

        void* javan_virtual_thread_builder_name(void* value, void* name) {
            javan_virtual_thread_name_state* state = javan_virtual_thread_builder_checked(value);
            state->counter_mode = 0;
            state->fixed_name = name;
            state->counter_prefix = NULL;
            return value;
        }

        void* javan_virtual_thread_builder_name_counter(void* value, void* prefix, long long start) {
            javan_virtual_thread_name_state* state = javan_virtual_thread_builder_checked(value);
            state->counter_mode = 1;
            state->next_counter = start;
            state->fixed_name = NULL;
            state->counter_prefix = prefix;
            return value;
        }

        void* javan_virtual_thread_builder_inherit_inheritable_thread_locals(void* value, int enabled) {
            javan_virtual_thread_name_state* state = javan_virtual_thread_builder_checked(value);
            state->inherit_inheritable_thread_locals = enabled != 0 ? 1 : 0;
            return value;
        }

        static void* javan_virtual_thread_name_state_next_name(javan_virtual_thread_name_state* state) {
            if (state == NULL) {
                javan_panic("invalid virtual thread naming state");
            }
            if (state->counter_mode == 0) {
                return state->fixed_name;
            }
            void* state_root = (void*) state;
            void* prefix_value = state->counter_prefix;
            void* builder_value = NULL;
            void* result = NULL;
            void** roots[] = {
                (void**) &state_root,
                (void**) &prefix_value,
                (void**) &builder_value,
                (void**) &result
            };
            javan_root_frame_push(roots, 4);
            builder_value = javan_stringbuilder_new();
            builder_value = javan_stringbuilder_append_string(builder_value, prefix_value);
            builder_value = javan_stringbuilder_append_long(builder_value, state->next_counter);
            result = javan_stringbuilder_to_string(builder_value);
            ((javan_virtual_thread_name_state*) state_root)->next_counter++;
            javan_root_frame_pop(roots);
            return result;
        }

        void* javan_virtual_thread_builder_factory(void* value) {
            void* builder_root = value;
            void* factory_value = NULL;
            void** roots[] = {
                (void**) &builder_root,
                (void**) &factory_value
            };
            javan_root_frame_push(roots, 2);
            javan_virtual_thread_name_state* builder = javan_virtual_thread_builder_checked(builder_root);
            factory_value = javan_virtual_thread_name_state_new(
                JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_FACTORY,
                JAVAN_VIRTUAL_THREAD_FACTORY_MAGIC
            );
            javan_virtual_thread_name_state* factory = javan_virtual_thread_factory_checked(factory_value);
            factory->counter_mode = builder->counter_mode;
            factory->inherit_inheritable_thread_locals = builder->inherit_inheritable_thread_locals;
            factory->next_counter = builder->next_counter;
            factory->fixed_name = builder->fixed_name;
            factory->counter_prefix = builder->counter_prefix;
            javan_root_frame_pop(roots);
            return factory_value;
        }

        static void javan_virtual_thread_name_state_thread_into(
            void** result,
            javan_virtual_thread_name_state* state,
            void* runnable,
            int start
        ) {
            if (result == NULL) {
                javan_panic("invalid virtual thread result");
            }
            javan_runtime_lock_enter();
            *result = NULL;
            javan_runtime_lock_leave();
            void* state_root = (void*) state;
            void* runnable_root = runnable;
            void* name_value = NULL;
            void** roots[] = {
                (void**) &state_root,
                (void**) &runnable_root,
                (void**) &name_value,
                result
            };
            javan_root_frame_push(roots, 4);
            javan_runtime_lock_enter();
            name_value = javan_virtual_thread_name_state_next_name((javan_virtual_thread_name_state*) state_root);
            javan_runtime_lock_leave();
            javan_thread_new_virtual_into(result);
            ((javan_thread*) *result)->inherit_inheritable_thread_locals = ((javan_virtual_thread_name_state*) state_root)->inherit_inheritable_thread_locals;
            if (name_value != NULL) {
                javan_thread_set_name(*result, name_value);
            }
            javan_thread_set_target(*result, runnable_root);
            if (start != 0) {
                javan_thread_start(*result);
            }
            javan_root_frame_pop(roots);
        }

        void javan_virtual_thread_builder_start_into(void** result, void* value, void* runnable) {
            javan_virtual_thread_name_state_thread_into(
                result,
                javan_virtual_thread_builder_checked(value),
                runnable,
                1
            );
        }

        void* javan_virtual_thread_builder_start(void* value, void* runnable) {
            void* result = NULL;
            javan_virtual_thread_builder_start_into(&result, value, runnable);
            return result;
        }

        void javan_virtual_thread_builder_unstarted_into(void** result, void* value, void* runnable) {
            javan_virtual_thread_name_state_thread_into(
                result,
                javan_virtual_thread_builder_checked(value),
                runnable,
                0
            );
        }

        void* javan_virtual_thread_builder_unstarted(void* value, void* runnable) {
            void* result = NULL;
            javan_virtual_thread_builder_unstarted_into(&result, value, runnable);
            return result;
        }

        void javan_virtual_thread_factory_new_thread_into(void** result, void* value, void* runnable) {
            javan_virtual_thread_name_state_thread_into(
                result,
                javan_virtual_thread_factory_checked(value),
                runnable,
                0
            );
        }

        void* javan_virtual_thread_factory_new_thread(void* value, void* runnable) {
            void* result = NULL;
            javan_virtual_thread_factory_new_thread_into(&result, value, runnable);
            return result;
        }

        void* javan_virtual_thread_builder_get_class(void* value) {
            javan_virtual_thread_builder_checked(value);
            return javan_runtime_class_new("java.lang.ThreadBuilders$VirtualThreadBuilder");
        }

        void* javan_virtual_thread_factory_get_class(void* value) {
            javan_virtual_thread_factory_checked(value);
            return javan_runtime_class_new("java.lang.ThreadBuilders$VirtualThreadFactory");
        }

        void* javan_virtual_thread_executor_get_class(void* value) {
            javan_virtual_thread_executor_checked(value);
            return javan_runtime_class_new("java.util.concurrent.ThreadPerTaskExecutor");
        }

        static char javan_enum_nanos[] = "NANOSECONDS";
        static char javan_enum_micros[] = "MICROSECONDS";
        static char javan_enum_millis[] = "MILLISECONDS";
        static char javan_enum_seconds[] = "SECONDS";
        static char javan_enum_minutes[] = "MINUTES";
        static char javan_enum_hours[] = "HOURS";
        static char javan_enum_days[] = "DAYS";
        static char javan_enum_replace[] = "REPLACE_EXISTING";
        static char javan_enum_nofollow[] = "NOFOLLOW_LINKS";

        typedef struct {
            char* value;
            const char* owner;
            const char* binary_name;
        } javan_builtin_enum_entry;

        static const javan_builtin_enum_entry javan_builtin_enum_entries[] = {
            {javan_enum_nanos, "java/util/concurrent/TimeUnit", "java.util.concurrent.TimeUnit"},
            {javan_enum_micros, "java/util/concurrent/TimeUnit", "java.util.concurrent.TimeUnit"},
            {javan_enum_millis, "java/util/concurrent/TimeUnit", "java.util.concurrent.TimeUnit"},
            {javan_enum_seconds, "java/util/concurrent/TimeUnit", "java.util.concurrent.TimeUnit"},
            {javan_enum_minutes, "java/util/concurrent/TimeUnit", "java.util.concurrent.TimeUnit"},
            {javan_enum_hours, "java/util/concurrent/TimeUnit", "java.util.concurrent.TimeUnit"},
            {javan_enum_days, "java/util/concurrent/TimeUnit", "java.util.concurrent.TimeUnit"},
            {javan_enum_replace, "java/nio/file/StandardCopyOption", "java.nio.file.StandardCopyOption"},
            {javan_enum_nofollow, "java/nio/file/LinkOption", "java.nio.file.LinkOption"}
        };

        void* javan_builtin_enum_constant(const char* owner, const char* name) {
            if (owner == NULL || name == NULL) {
                javan_panic("invalid builtin enum constant");
            }
            const unsigned long count = sizeof(javan_builtin_enum_entries) / sizeof(javan_builtin_enum_entries[0]);
            for (unsigned long index = 0; index < count; index++) {
                const javan_builtin_enum_entry* entry = &javan_builtin_enum_entries[index];
                if (strcmp(owner, entry->owner) == 0 && strcmp(name, entry->value) == 0) {
                    return entry->value;
                }
            }
            javan_panic("unsupported builtin enum constant");
            return NULL;
        }

        const char* javan_builtin_enum_type(void* value) {
            const unsigned long count = sizeof(javan_builtin_enum_entries) / sizeof(javan_builtin_enum_entries[0]);
            for (unsigned long index = 0; index < count; index++) {
                if (value == (void*) javan_builtin_enum_entries[index].value) {
                    return javan_builtin_enum_entries[index].binary_name;
                }
            }
            return NULL;
        }

        static int javan_runtime_class_type_id_for_runtime_kind(int runtime_kind) {
            if (runtime_kind == JAVAN_RUNTIME_KIND_ATOMIC_INTEGER) {
                return JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_INTEGER;
            }
            if (runtime_kind == JAVAN_RUNTIME_KIND_ATOMIC_LONG) {
                return JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_LONG;
            }
            return 0;
        }

        static int javan_runtime_is_number_type_id(int type_id) {
            return type_id == JAVAN_TYPE_JAVA_LANG_BYTE
                || type_id == JAVAN_TYPE_JAVA_LANG_SHORT
                || type_id == JAVAN_TYPE_JAVA_LANG_INTEGER
                || type_id == JAVAN_TYPE_JAVA_LANG_LONG
                || type_id == JAVAN_TYPE_JAVA_LANG_FLOAT
                || type_id == JAVAN_TYPE_JAVA_LANG_DOUBLE
                || type_id == JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_INTEGER
                || type_id == JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_LONG;
        }

        static int javan_runtime_class_accepts_type_id(javan_runtime_class_state* state, int type_id) {
            if (state == NULL || type_id == 0) {
                return 0;
            }
            if (state->exact_type_id == type_id) {
                return 1;
            }
            if (state->exact_type_id == JAVAN_CLASS_EXACT_NUMBER
                && javan_runtime_is_number_type_id(type_id) != 0) {
                return 1;
            }
            for (int index = 0; index < state->assignable_count; index++) {
                if (state->assignable_type_ids[index] == type_id) {
                    return 1;
                }
            }
            javan_type_assignability_fn resolver = atomic_load_explicit(&javan_type_assignability, memory_order_acquire);
            if (state->exact_type_id > 0 && resolver != NULL) {
                return resolver(state->exact_type_id, type_id);
            }
            return 0;
        }

        static int javan_runtime_class_builtin_instance(javan_runtime_class_state* state, void* object_value) {
            if (state->exact_type_id == JAVAN_CLASS_EXACT_OBJECT) {
                return object_value != NULL ? 1 : 0;
            }
            const char* enum_type = javan_builtin_enum_type(object_value);
            const int application_enum = javan_application_enum_type_id(object_value);
            if (enum_type != NULL || application_enum != 0) {
                if ((enum_type != NULL && strcmp(state->binary_name, enum_type) == 0)
                    || (application_enum != 0 && javan_runtime_class_accepts_type_id(state, application_enum) != 0)
                    || strcmp(state->binary_name, "java.lang.Enum") == 0
                    || strcmp(state->binary_name, "java.io.Serializable") == 0
                    || strcmp(state->binary_name, "java.lang.Comparable") == 0
                    || strcmp(state->binary_name, "java.lang.constant.Constable") == 0) {
                    return 1;
                }
                if (enum_type != NULL && (strcmp(enum_type, "java.nio.file.StandardCopyOption") == 0
                        || strcmp(enum_type, "java.nio.file.LinkOption") == 0)
                    && strcmp(state->binary_name, "java.nio.file.CopyOption") == 0) {
                    return 1;
                }
                if (enum_type != NULL && strcmp(enum_type, "java.nio.file.LinkOption") == 0
                    && strcmp(state->binary_name, "java.nio.file.OpenOption") == 0) {
                    return 1;
                }
                return 0;
            }
            javan_allocation_metadata snapshot;
            int found = javan_find_allocation(object_value, &snapshot);
            int runtime_type_id = found != 0
                ? javan_runtime_class_type_id_for_runtime_kind(snapshot.runtime_kind)
                : 0;
            if (runtime_type_id != 0 && javan_runtime_class_accepts_type_id(state, runtime_type_id) != 0) {
                return 1;
            }
            if (found != 0 && snapshot.runtime_kind == JAVAN_RUNTIME_KIND_FIELD) {
                if (strcmp(state->binary_name, "java.lang.reflect.Field") == 0
                    || strcmp(state->binary_name, "java.lang.reflect.AccessibleObject") == 0
                    || strcmp(state->binary_name, "java.lang.reflect.Member") == 0
                    || strcmp(state->binary_name, "java.lang.reflect.AnnotatedElement") == 0) return 1;
            }
            if (found != 0 && snapshot.runtime_kind == JAVAN_RUNTIME_KIND_CONSTRUCTOR) {
                if (strcmp(state->binary_name, "java.lang.reflect.Constructor") == 0
                    || strcmp(state->binary_name, "java.lang.reflect.Executable") == 0
                    || strcmp(state->binary_name, "java.lang.reflect.AccessibleObject") == 0
                    || strcmp(state->binary_name, "java.lang.reflect.Member") == 0
                    || strcmp(state->binary_name, "java.lang.reflect.GenericDeclaration") == 0
                    || strcmp(state->binary_name, "java.lang.reflect.AnnotatedElement") == 0) return 1;
            }
            if (state->exact_type_id == JAVAN_CLASS_EXACT_STRING) {
                if (found != 0 && snapshot.runtime_kind == JAVAN_RUNTIME_KIND_STRING) {
                    return 1;
                }
                if (found == 0 && javan_registered_type_id(object_value) == 0 && javan_probably_string_key(object_value) != 0) {
                    return 1;
                }
                return 0;
            }
            if (state->exact_type_id == JAVAN_CLASS_EXACT_ARRAY_LIST) {
                return found != 0 && snapshot.runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_LIST ? 1 : 0;
            }
            if (state->exact_type_id == JAVAN_CLASS_EXACT_HASH_MAP) {
                return found != 0 && snapshot.runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_MAP ? 1 : 0;
            }
            if (state->exact_type_id == JAVAN_CLASS_EXACT_CLASS) {
                return javan_runtime_class_registry_contains(object_value);
            }
            if (state->exact_type_id == JAVAN_CLASS_EXACT_CLASS_LOADER) {
                return javan_is_system_class_loader(object_value);
            }
            if (state->is_array != 0) {
                if (found == 0 || snapshot.kind != JAVAN_HEAP_KIND_ARRAY) {
                    return 0;
                }
                return javan_class_is_assignable_from((void*) state, javan_object_get_class(object_value));
            }
            return 0;
        }

        int javan_class_is_instance(void* class_value, void* object_value) {
            if (object_value == NULL) {
                return 0;
            }
            javan_runtime_lock_enter();
            javan_runtime_class_state* state = javan_runtime_class_checked_unlocked(class_value);
            if (javan_runtime_class_builtin_instance(state, object_value) != 0) {
                javan_runtime_lock_leave();
                return 1;
            }
            int object_type_id = javan_registered_type_id(object_value);
            int result = object_type_id != 0 ? javan_runtime_class_accepts_type_id(state, object_type_id) : 0;
            javan_runtime_lock_leave();
            return result;
        }

        void* javan_class_cast(void* class_value, void* object_value) {
            if (class_value == NULL) {
                javan_pending_throw(
                    "java/lang/NullPointerException",
                    NULL, NULL, NULL, NULL, -1, -1, NULL
                );
                return NULL;
            }
            if (object_value == NULL) {
                return NULL;
            }
            if (javan_class_is_instance(class_value, object_value) != 0) {
                return object_value;
            }
            javan_pending_throw(
                "java/lang/ClassCastException",
                NULL, NULL, NULL, NULL, -1, -1, NULL
            );
            return NULL;
        }

        int javan_class_is_enum(void* class_value) {
            javan_runtime_lock_enter();
            int result = javan_runtime_class_checked_unlocked(class_value)->is_enum;
            javan_runtime_lock_leave();
            return result;
        }

        int javan_class_is_array(void* class_value) {
            javan_runtime_lock_enter();
            int result = javan_runtime_class_checked_unlocked(class_value)->is_array;
            javan_runtime_lock_leave();
            return result;
        }

        int javan_class_is_compiled(void* class_value) {
            javan_runtime_lock_enter();
            javan_runtime_class_state* state = javan_runtime_class_checked_unlocked(class_value);
            int result = state->exact_type_id > 0 && javan_type_descriptor_for(state->exact_type_id) != NULL;
            javan_runtime_lock_leave();
            return result;
        }

        int javan_class_is_primitive(void* class_value) {
            javan_runtime_lock_enter();
            int result = javan_runtime_class_is_primitive_exact_type_id(
                javan_runtime_class_checked_unlocked(class_value)->exact_type_id
            );
            javan_runtime_lock_leave();
            return result;
        }

        int javan_class_is_assignable_from(void* target, void* source) {
            void* target_root = target;
            void* source_root = source;
            void* target_component = NULL;
            void* source_component = NULL;
            void** roots[] = {
                (void**) &target_root,
                (void**) &source_root,
                (void**) &target_component,
                (void**) &source_component
            };
            javan_root_frame_push(roots, 4);
            javan_runtime_lock_enter();
            int result = 0;
            javan_runtime_class_state* target_state = javan_runtime_class_checked_unlocked(target_root);
            javan_runtime_class_state* source_state = javan_runtime_class_checked_unlocked(source_root);
            if (strcmp(target_state->binary_name, source_state->binary_name) == 0) {
                result = 1;
            } else if (target_state->exact_type_id == JAVAN_CLASS_EXACT_OBJECT) {
                result = javan_runtime_class_is_primitive_exact_type_id(source_state->exact_type_id) == 0 ? 1 : 0;
            } else if (strcmp(source_state->binary_name, "java.lang.reflect.Constructor") == 0
                && (strcmp(target_state->binary_name, "java.lang.reflect.Executable") == 0
                    || strcmp(target_state->binary_name, "java.lang.reflect.AccessibleObject") == 0
                    || strcmp(target_state->binary_name, "java.lang.reflect.Member") == 0
                    || strcmp(target_state->binary_name, "java.lang.reflect.GenericDeclaration") == 0
                    || strcmp(target_state->binary_name, "java.lang.reflect.AnnotatedElement") == 0)) {
                result = 1;
            } else if (source_state->exact_type_id != 0) {
                result = javan_runtime_class_accepts_type_id(target_state, source_state->exact_type_id);
            } else if (target_state->is_array != 0 && source_state->is_array != 0) {
                target_component = javan_runtime_class_component_type_from_binary_name(target_state->binary_name);
                source_component = javan_runtime_class_component_type_from_binary_name(source_state->binary_name);
                if (target_component != NULL && source_component != NULL) {
                    result = javan_class_is_assignable_from(target_component, source_component);
                }
            }
            javan_runtime_lock_leave();
            javan_root_frame_pop(roots);
            return result;
        }

        void* javan_object_get_class(void* value) {
            if (value == NULL) {
                javan_panic("null object");
            }
            const char* enum_type = javan_builtin_enum_type(value);
            if (enum_type != NULL) {
                return javan_runtime_class_literal(enum_type, 0, 1, 0, 0);
            }
            const int application_enum = javan_application_enum_type_id(value);
            if (application_enum != 0) {
                JavanTypeDescriptor* descriptor = javan_type_descriptor_for(application_enum);
                if (descriptor == NULL || descriptor->name == NULL || descriptor->is_enum == 0) {
                    javan_panic("invalid application enum metadata");
                }
                return javan_runtime_class_literal(descriptor->name, application_enum, 1, 0, 1, application_enum);
            }
            if (javan_is_system_class_loader(value) != 0) {
                return javan_runtime_class_literal("java.lang.ClassLoader", JAVAN_CLASS_EXACT_CLASS_LOADER, 0, 0, 0);
            }
            if (javan_runtime_class_registry_contains(value) != 0) {
                return javan_runtime_class_literal("java.lang.Class", JAVAN_CLASS_EXACT_CLASS, 0, 0, 0);
            }
            javan_allocation_metadata snapshot;
            int found = javan_find_allocation(value, &snapshot);
            if (found != 0 && snapshot.runtime_kind == JAVAN_RUNTIME_KIND_CONSTRUCTOR) {
                return javan_runtime_class_literal("java.lang.reflect.Constructor", 0, 0, 0, 0);
            }
            if (found != 0 && snapshot.runtime_kind == JAVAN_RUNTIME_KIND_FIELD) {
                return javan_runtime_class_literal("java.lang.reflect.Field", 0, 0, 0, 0);
            }
            if (found != 0 && snapshot.runtime_kind == JAVAN_RUNTIME_KIND_PLAIN_OBJECT) {
                return javan_runtime_class_literal("java.lang.Object", JAVAN_CLASS_EXACT_OBJECT, 0, 0, 0);
            }
            if (found != 0 && snapshot.kind == JAVAN_HEAP_KIND_ARRAY) {
                if (snapshot.array_class_name == NULL || snapshot.array_class_name[0] == '\\0') {
                    javan_panic("unsupported array class metadata");
                }
                return javan_runtime_class_literal(snapshot.array_class_name, 0, 0, 1, 0);
            }
            if (found != 0 && snapshot.runtime_kind == JAVAN_RUNTIME_KIND_CAUGHT_THROWABLE) {
                const char* internal_name = ((javan_caught_throwable*) value)->throwable_type;
                char binary_name[256];
                int index = 0;
                while (internal_name[index] != '\\0' && index < 255) {
                    binary_name[index] = internal_name[index] == '/' ? '.' : internal_name[index];
                    index++;
                }
                binary_name[index] = '\\0';
                return javan_runtime_class_from_binary_name(binary_name);
            }
            int type_id = found != 0
                ? javan_runtime_class_type_id_for_runtime_kind(snapshot.runtime_kind)
                : 0;
            if (type_id == 0) {
                type_id = javan_registered_type_id(value);
            }
            if (type_id > 0) {
                JavanTypeDescriptor* descriptor = javan_type_descriptor_for(type_id);
                if (descriptor != NULL && descriptor->name != NULL) {
                    return javan_runtime_class_literal(descriptor->name, type_id, descriptor->is_enum, 0, 1, type_id);
                }
                javan_panic("unsupported generated object type");
            }
            if (found != 0 && snapshot.runtime_kind == JAVAN_RUNTIME_KIND_STRING) {
                return javan_runtime_class_literal("java.lang.String", JAVAN_CLASS_EXACT_STRING, 0, 0, 0);
            }
            if (found == 0 && type_id == 0 && javan_probably_string_key(value) != 0) {
                return javan_runtime_class_literal("java.lang.String", JAVAN_CLASS_EXACT_STRING, 0, 0, 0);
            }
            if (found != 0 && snapshot.runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_LIST) {
                return javan_runtime_class_literal("java.util.ArrayList", JAVAN_CLASS_EXACT_ARRAY_LIST, 0, 0, 0);
            }
            if (found != 0 && snapshot.runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_MAP) {
                return javan_runtime_class_literal("java.util.HashMap", JAVAN_CLASS_EXACT_HASH_MAP, 0, 0, 0);
            }
            const unsigned long platform_count = sizeof(javan_platform_class_entries) / sizeof(javan_platform_class_entries[0]);
            for (unsigned long index = 0; index < platform_count; index++) {
                if (type_id == javan_platform_class_entries[index].type_id) {
                    return javan_runtime_class_literal(
                        javan_platform_class_entries[index].binary_name,
                        type_id,
                        0,
                        0,
                        0
                    );
                }
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_THREAD) {
                return javan_runtime_class_literal("java.lang.Thread", JAVAN_TYPE_JAVA_LANG_THREAD, 0, 0, 0);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_THREAD_LOCAL) {
                return javan_runtime_class_literal("java.lang.ThreadLocal", JAVAN_TYPE_JAVA_LANG_THREAD_LOCAL, 0, 0, 0);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_INHERITABLE_THREAD_LOCAL) {
                return javan_runtime_class_literal("java.lang.InheritableThreadLocal", JAVAN_TYPE_JAVA_LANG_INHERITABLE_THREAD_LOCAL, 0, 0, 0);
            }
            if (type_id == JAVAN_TYPE_JAVA_TIME_DURATION) {
                return javan_runtime_class_literal("java.time.Duration", JAVAN_TYPE_JAVA_TIME_DURATION, 0, 0, 0);
            }
            if (type_id == JAVAN_TYPE_JAVA_TIME_FORMAT_DATE_TIME_FORMATTER) {
                return javan_runtime_class_literal("java.time.format.DateTimeFormatter", JAVAN_TYPE_JAVA_TIME_FORMAT_DATE_TIME_FORMATTER, 0, 0, 0);
            }
            if (type_id == JAVAN_TYPE_JAVA_TIME_FORMAT_DATE_TIME_FORMATTER_BUILDER) {
                return javan_runtime_class_literal("java.time.format.DateTimeFormatterBuilder", JAVAN_TYPE_JAVA_TIME_FORMAT_DATE_TIME_FORMATTER_BUILDER, 0, 0, 0);
            }
            if (type_id == JAVAN_TYPE_JAVA_TIME_FORMAT_TEXT_STYLE) {
                return javan_runtime_class_literal("java.time.format.TextStyle", JAVAN_TYPE_JAVA_TIME_FORMAT_TEXT_STYLE, 0, 0, 0);
            }
            if (type_id == JAVAN_TYPE_JAVA_UTIL_LOCALE) {
                return javan_runtime_class_literal("java.util.Locale", JAVAN_TYPE_JAVA_UTIL_LOCALE, 0, 0, 0);
            }
            if (type_id == JAVAN_TYPE_JAVA_NIO_CHARSET_CHARSET) {
                return javan_runtime_class_literal("java.nio.charset.Charset", JAVAN_TYPE_JAVA_NIO_CHARSET_CHARSET, 0, 0, 0);
            }
            if (type_id == JAVAN_TYPE_JAVA_NIO_FILE_ATTRIBUTE_FILE_TIME) {
                return javan_runtime_class_literal("java.nio.file.attribute.FileTime", JAVAN_TYPE_JAVA_NIO_FILE_ATTRIBUTE_FILE_TIME, 0, 0, 0);
            }
            javan_panic("unsupported getClass runtime object");
            return NULL;
        }

        void* javan_runtime_class_get_name(void* value) {
            void* class_root = value;
            void* result = NULL;
            void** roots[] = {
                (void**) &class_root,
                (void**) &result
            };
            javan_root_frame_push(roots, 2);
            javan_runtime_lock_enter();
            result = javan_string_from(javan_runtime_class_checked_unlocked(class_root)->binary_name);
            javan_runtime_lock_leave();
            javan_root_frame_pop(roots);
            return result;
        }

        int javan_class_name_equals(void* value, const char* expected) {
            if (value == NULL || expected == NULL) {
                return 0;
            }
            javan_runtime_lock_enter();
            int result = strcmp(javan_runtime_class_checked_unlocked(value)->binary_name, expected) == 0 ? 1 : 0;
            javan_runtime_lock_leave();
            return result;
        }

        """;

    private static final String SOURCE_HEAP_ALLOC_METHODS = """

        typedef struct {
            const JavanMethodMetadata* metadata;
            int access_override;
        } javan_method_value;

        static const JavanMethodMetadata* javan_method_metadata_checked(
            const JavanMethodMetadata* metadata
        ) {
            if (metadata == NULL) {
                javan_panic("null method metadata");
            }
            if (metadata->magic != JAVAN_METHOD_METADATA_MAGIC
                || metadata->parameter_count < 0
                || metadata->name == NULL
                || metadata->declaring_name == NULL
                || metadata->declaring_nest_name == NULL
                || metadata->return_name == NULL
                || (metadata->parameter_count > 0 && metadata->parameter_names == NULL)
                || metadata->protected_override_caller_count < 0
                || (metadata->protected_override_caller_count > 0
                    && metadata->protected_override_caller_names == NULL)) {
                javan_panic("invalid method metadata");
            }
            return metadata;
        }

        static javan_method_value* javan_method_checked_unlocked(void* value) {
            javan_allocation_node* node = javan_find_allocation_locked(value, NULL);
            if (node == NULL
                || node->kind != JAVAN_HEAP_KIND_RUNTIME
                || (node->runtime_kind != JAVAN_RUNTIME_KIND_METHOD
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_CONSTRUCTOR
                    && node->runtime_kind != JAVAN_RUNTIME_KIND_FIELD)) {
                javan_panic("invalid Method object");
            }
            javan_method_value* method = (javan_method_value*) value;
            javan_method_metadata_checked(method->metadata);
            return method;
        }

        void* javan_method_new(const JavanMethodMetadata* metadata) {
            javan_method_metadata_checked(metadata);
            void* result = NULL;
            void** roots[] = {(void**) &result};
            javan_root_frame_push(roots, 1);
            javan_alloc_runtime_rooted(sizeof(javan_method_value), &result, JAVAN_RUNTIME_KIND_METHOD);
            javan_method_value* method = (javan_method_value*) result;
            method->metadata = metadata;
            method->access_override = 0;
            javan_root_frame_pop(roots);
            return result;
        }

        void javan_field_new_into(void** result, const JavanMethodMetadata* metadata) {
            javan_method_metadata_checked(metadata);
            javan_alloc_runtime_rooted(sizeof(javan_method_value), result, JAVAN_RUNTIME_KIND_FIELD);
            javan_method_value* field = (javan_method_value*) *result;
            field->metadata = metadata;
            field->access_override = 0;
        }

        void javan_constructor_new_into(void** result, const JavanMethodMetadata* metadata) {
            javan_method_metadata_checked(metadata);
            javan_alloc_runtime_rooted(sizeof(javan_method_value), result, JAVAN_RUNTIME_KIND_CONSTRUCTOR);
            javan_method_value* constructor = (javan_method_value*) *result;
            constructor->metadata = metadata;
            constructor->access_override = 0;
        }

        const JavanMethodMetadata* javan_method_metadata(void* value) {
            javan_runtime_lock_enter();
            const JavanMethodMetadata* result = javan_method_checked_unlocked(value)->metadata;
            javan_runtime_lock_leave();
            return result;
        }

        int javan_method_access_override(void* value) {
            javan_runtime_lock_enter();
            int result = javan_method_checked_unlocked(value)->access_override;
            javan_runtime_lock_leave();
            return result;
        }

        int javan_method_set_accessible(void* value, int accessible, void* caller_name_value) {
            const char* caller_name = (const char*) caller_name_value;
            if (caller_name == NULL || caller_name[0] == '\\0') {
                javan_panic("missing Method access caller");
            }
            void* method_root = value;
            void** roots[] = {(void**) &method_root};
            javan_root_frame_push(roots, 1);
            const JavanMethodMetadata* metadata = javan_method_metadata(method_root);
            int allowed = metadata->override_allowed;
            for (int index = 0; accessible != 0 && allowed == 0
                && index < metadata->protected_override_caller_count; index++) {
                if (strcmp(caller_name, metadata->protected_override_caller_names[index]) == 0) {
                    allowed = 1;
                }
            }
            if (accessible != 0 && allowed == 0) {
                javan_root_frame_pop(roots);
                return 0;
            }
            javan_runtime_lock_enter();
            javan_method_value* method = javan_method_checked_unlocked(method_root);
            method->access_override = accessible == 0 ? 0 : 1;
            javan_runtime_lock_leave();
            javan_root_frame_pop(roots);
            return 1;
        }

        static int javan_method_name_prefix_equal(
            const char* left,
            const char* right,
            char delimiter
        ) {
            const char* left_end = strrchr(left, delimiter);
            const char* right_end = strrchr(right, delimiter);
            unsigned long left_length = left_end == NULL ? 0UL : (unsigned long) (left_end - left);
            unsigned long right_length = right_end == NULL ? 0UL : (unsigned long) (right_end - right);
            return left_length == right_length && strncmp(left, right, left_length) == 0 ? 1 : 0;
        }

        static int javan_method_can_access_impl(
            void* value,
            void* target,
            void* caller_name_value,
            void* caller_nest_name_value,
            int validate_target
        ) {
            const char* caller_name = (const char*) caller_name_value;
            const char* caller_nest_name = (const char*) caller_nest_name_value;
            if (caller_name == NULL || caller_name[0] == '\\0'
                || caller_nest_name == NULL || caller_nest_name[0] == '\\0') {
                javan_panic("missing Method access caller");
            }
            void* method_root = value;
            void* target_root = target;
            void* declaring_class = NULL;
            void* caller_class = NULL;
            void** roots[] = {
                (void**) &method_root,
                (void**) &target_root,
                (void**) &declaring_class,
                (void**) &caller_class
            };
            javan_root_frame_push(roots, 4);
            const JavanMethodMetadata* metadata = javan_method_metadata(method_root);
            const int constructor = strcmp(metadata->name, "<init>") == 0;
            const int static_method = (metadata->modifiers & 0x0008) != 0 || constructor;
            declaring_class = javan_runtime_class_from_binary_name(metadata->declaring_name);
            if (validate_target && ((static_method && target_root != NULL)
                || (!static_method && (target_root == NULL
                    || javan_class_is_instance(declaring_class, target_root) == 0)))) {
                javan_root_frame_pop(roots);
                return -1;
            }
            if (javan_method_access_override(method_root) != 0) {
                javan_root_frame_pop(roots);
                return 1;
            }
            const int public_method = (metadata->modifiers & 0x0001) != 0;
            const int private_method = (metadata->modifiers & 0x0002) != 0;
            const int protected_method = (metadata->modifiers & 0x0004) != 0;
            const int same_package = javan_method_name_prefix_equal(
                caller_name, metadata->declaring_name, '.'
            );
            int accessible = 0;
            if (private_method) {
                accessible = strcmp(caller_nest_name, metadata->declaring_nest_name) == 0 ? 1 : 0;
            } else if (same_package) {
                accessible = 1;
            } else if (metadata->declaring_public != 0 && public_method) {
                accessible = 1;
            } else if (metadata->declaring_public != 0 && protected_method && !constructor) {
                caller_class = javan_runtime_class_from_binary_name(caller_name);
                accessible = javan_class_is_assignable_from(declaring_class, caller_class);
                if (accessible != 0 && !static_method) {
                    accessible = javan_class_is_instance(caller_class, target_root);
                }
            }
            javan_root_frame_pop(roots);
            return accessible;
        }

        int javan_method_can_access(void* value, void* target, void* caller_name, void* caller_nest_name) {
            return javan_method_can_access_impl(value, target, caller_name, caller_nest_name, 1);
        }

        int javan_field_caller_can_access(void* value, void* target, void* caller_name, void* caller_nest_name) {
            return javan_method_can_access_impl(value, target, caller_name, caller_nest_name, 0);
        }

        void* javan_method_get_name(void* value) {
            const JavanMethodMetadata* metadata = javan_method_metadata(value);
            return (void*) (strcmp(metadata->name, "<init>") == 0 ? metadata->declaring_name : metadata->name);
        }

        void* javan_method_get_declaring_class(void* value) {
            void* result = javan_runtime_class_from_binary_name(
                javan_method_metadata(value)->declaring_name
            );
            if (result == NULL) {
                javan_panic("unknown declaring class metadata");
            }
            return result;
        }

        int javan_method_get_parameter_count(void* value) {
            return javan_method_metadata(value)->parameter_count;
        }

        void javan_method_get_parameter_types(void** result, void* value) {
            void* method_root = value;
            void** roots[] = {(void**) &method_root, result};
            javan_root_frame_push(roots, 2);
            const JavanMethodMetadata* metadata = javan_method_metadata(method_root);
            javan_runtime_lock_enter();
            *result = javan_object_array_new(metadata->parameter_count, "[Ljava.lang.Class;");
            javan_runtime_lock_leave();
            for (int index = 0; index < metadata->parameter_count; index++) {
                javan_object_array_set(
                    *result,
                    index,
                    javan_runtime_class_from_binary_name(metadata->parameter_names[index])
                );
            }
            javan_root_frame_pop(roots);
        }

        int javan_field_type_supported(void* value) {
            const char* name = javan_method_metadata(value)->return_name;
            const int array = *name == '[';
            while (*name == '[') name++;
            if (array && name[0] != '\\0' && name[1] == '\\0' && strchr("ZBSCIJFD", name[0]) != NULL) return 1;
            if (array && *name == 'L') {
                unsigned long length = (unsigned long) strlen(name);
                if (length < 3UL || name[length - 1UL] != ';') return 0;
                char* component = (char*) javan_raw_calloc_retry(length - 1UL);
                if (component == NULL) javan_panic("out of memory");
                memcpy(component, name + 1, length - 2UL);
                int supported = javan_runtime_class_known_exact_type_id(component) != 0
                    || javan_runtime_class_type_id_for_binary_name(component) != 0;
                free(component);
                return supported;
            }
            return javan_runtime_class_known_exact_type_id(name) != 0
                || javan_runtime_class_type_id_for_binary_name(name) != 0;
        }

        void* javan_method_get_return_type(void* value) {
            return javan_runtime_class_from_binary_name(javan_method_metadata(value)->return_name);
        }

        int javan_method_get_modifiers(void* value) {
            return javan_method_metadata(value)->modifiers;
        }

        static void javan_reflection_argument_failure(void) {
            javan_pending_throw(
                "java/lang/IllegalArgumentException",
                javan_string_from("argument type mismatch"),
                NULL, NULL, NULL, -1, -1, NULL
            );
        }

        int javan_reflection_argument_count(void* arguments) {
            if (arguments == NULL) {
                return 0;
            }
            if (javan_object_builtin_instance_of(arguments, JAVAN_BUILTIN_INSTANCEOF_OBJECT_ARRAY) == 0) {
                javan_reflection_argument_failure();
                return 0;
            }
            return javan_array_length(arguments);
        }

        static void* javan_reflection_argument(void* arguments, int index) {
            return javan_object_array_get(arguments, index);
        }

        int javan_reflection_convert_value(void* value, int expected_kind, const char* expected_name, void* result) {
            if (result == NULL) {
                javan_panic("missing reflection conversion result");
            }
            if (expected_name != NULL) {
                *((void**) result) = value;
                if (value == NULL) {
                    return 1;
                }
                void* expected = javan_runtime_class_from_binary_name(expected_name);
                if (expected != NULL && javan_class_is_instance(expected, value) != 0) {
                    return 1;
                }
                javan_reflection_argument_failure();
                return 0;
            }
            const int type = javan_registered_type_id(value);
            if (expected_kind == 'Z' && type == JAVAN_TYPE_JAVA_LANG_BOOLEAN) {
                *((int*) result) = ((javan_boxed_boolean*) value)->value;
                return 1;
            }
            if (expected_kind == 'B' && type == JAVAN_TYPE_JAVA_LANG_BYTE) {
                *((int*) result) = ((javan_boxed_byte*) value)->value;
                return 1;
            }
            if ((expected_kind == 'S' || expected_kind == 'I') && type == JAVAN_TYPE_JAVA_LANG_BYTE) {
                *((int*) result) = ((javan_boxed_byte*) value)->value;
                return 1;
            }
            if ((expected_kind == 'S' || expected_kind == 'I') && type == JAVAN_TYPE_JAVA_LANG_SHORT) {
                *((int*) result) = ((javan_boxed_short*) value)->value;
                return 1;
            }
            if (expected_kind == 'C' && type == JAVAN_TYPE_JAVA_LANG_CHARACTER) {
                *((int*) result) = ((javan_boxed_character*) value)->value;
                return 1;
            }
            if (expected_kind == 'I' && type == JAVAN_TYPE_JAVA_LANG_CHARACTER) {
                *((int*) result) = ((javan_boxed_character*) value)->value;
                return 1;
            }
            if (expected_kind == 'I' && type == JAVAN_TYPE_JAVA_LANG_INTEGER) {
                *((int*) result) = ((javan_boxed_int*) value)->value;
                return 1;
            }
            if (expected_kind == 'J') {
                int matched = 1;
                if (type == JAVAN_TYPE_JAVA_LANG_BYTE) *((long long*) result) = ((javan_boxed_byte*) value)->value;
                else if (type == JAVAN_TYPE_JAVA_LANG_SHORT) *((long long*) result) = ((javan_boxed_short*) value)->value;
                else if (type == JAVAN_TYPE_JAVA_LANG_CHARACTER) *((long long*) result) = ((javan_boxed_character*) value)->value;
                else if (type == JAVAN_TYPE_JAVA_LANG_INTEGER) *((long long*) result) = ((javan_boxed_int*) value)->value;
                else if (type == JAVAN_TYPE_JAVA_LANG_LONG) *((long long*) result) = ((javan_boxed_long*) value)->value;
                else matched = 0;
                if (matched != 0) return 1;
            }
            if (expected_kind == 'F') {
                int matched = 1;
                if (type == JAVAN_TYPE_JAVA_LANG_BYTE) *((float*) result) = (float) ((javan_boxed_byte*) value)->value;
                else if (type == JAVAN_TYPE_JAVA_LANG_SHORT) *((float*) result) = (float) ((javan_boxed_short*) value)->value;
                else if (type == JAVAN_TYPE_JAVA_LANG_CHARACTER) *((float*) result) = (float) ((javan_boxed_character*) value)->value;
                else if (type == JAVAN_TYPE_JAVA_LANG_INTEGER) *((float*) result) = (float) ((javan_boxed_int*) value)->value;
                else if (type == JAVAN_TYPE_JAVA_LANG_LONG) *((float*) result) = (float) ((javan_boxed_long*) value)->value;
                else if (type == JAVAN_TYPE_JAVA_LANG_FLOAT) *((float*) result) = ((javan_boxed_float*) value)->value;
                else matched = 0;
                if (matched != 0) return 1;
            }
            if (expected_kind == 'D') {
                int matched = 1;
                if (type == JAVAN_TYPE_JAVA_LANG_BYTE) *((double*) result) = (double) ((javan_boxed_byte*) value)->value;
                else if (type == JAVAN_TYPE_JAVA_LANG_SHORT) *((double*) result) = (double) ((javan_boxed_short*) value)->value;
                else if (type == JAVAN_TYPE_JAVA_LANG_CHARACTER) *((double*) result) = (double) ((javan_boxed_character*) value)->value;
                else if (type == JAVAN_TYPE_JAVA_LANG_INTEGER) *((double*) result) = (double) ((javan_boxed_int*) value)->value;
                else if (type == JAVAN_TYPE_JAVA_LANG_LONG) *((double*) result) = (double) ((javan_boxed_long*) value)->value;
                else if (type == JAVAN_TYPE_JAVA_LANG_FLOAT) *((double*) result) = (double) ((javan_boxed_float*) value)->value;
                else if (type == JAVAN_TYPE_JAVA_LANG_DOUBLE) *((double*) result) = ((javan_boxed_double*) value)->value;
                else matched = 0;
                if (matched != 0) return 1;
            }
            javan_reflection_argument_failure();
            return 0;
        }

        void* javan_reflection_object_argument(void* arguments, int index, const char* expected_name) {
            void* result = NULL;
            javan_reflection_convert_value(javan_reflection_argument(arguments, index), 0, expected_name, &result);
            return result;
        }

        int javan_reflection_int_argument(void* arguments, int index, int expected_kind) {
            int result = 0;
            javan_reflection_convert_value(javan_reflection_argument(arguments, index), expected_kind, NULL, &result);
            return result;
        }

        long long javan_reflection_long_argument(void* arguments, int index) {
            long long result = 0;
            javan_reflection_convert_value(javan_reflection_argument(arguments, index), 'J', NULL, &result);
            return result;
        }

        float javan_reflection_float_argument(void* arguments, int index) {
            float result = 0.0F;
            javan_reflection_convert_value(javan_reflection_argument(arguments, index), 'F', NULL, &result);
            return result;
        }

        double javan_reflection_double_argument(void* arguments, int index) {
            double result = 0.0;
            javan_reflection_convert_value(javan_reflection_argument(arguments, index), 'D', NULL, &result);
            return result;
        }

        static const char* javan_runtime_class_primitive_type_name(int exact_type_id) {
            switch (exact_type_id) {
                case JAVAN_CLASS_EXACT_PRIMITIVE_BOOLEAN:
                    return "boolean";
                case JAVAN_CLASS_EXACT_PRIMITIVE_BYTE:
                    return "byte";
                case JAVAN_CLASS_EXACT_PRIMITIVE_SHORT:
                    return "short";
                case JAVAN_CLASS_EXACT_PRIMITIVE_CHAR:
                    return "char";
                case JAVAN_CLASS_EXACT_PRIMITIVE_INT:
                    return "int";
                case JAVAN_CLASS_EXACT_PRIMITIVE_LONG:
                    return "long";
                case JAVAN_CLASS_EXACT_PRIMITIVE_FLOAT:
                    return "float";
                case JAVAN_CLASS_EXACT_PRIMITIVE_DOUBLE:
                    return "double";
                case JAVAN_CLASS_EXACT_PRIMITIVE_VOID:
                    return "void";
                default:
                    return NULL;
            }
        }

        void* javan_class_type_name(void* class_value) {
            void* class_root = class_value;
            void* result = NULL;
            void** roots[] = {
                (void**) &class_root,
                (void**) &result
            };
            javan_root_frame_push(roots, 2);
            javan_runtime_lock_enter();
            javan_runtime_class_state* state = javan_runtime_class_checked_unlocked(class_root);
            const char* primitive_name = javan_runtime_class_primitive_type_name(state->exact_type_id);
            if (primitive_name != NULL) {
                result = javan_string_from(primitive_name);
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return result;
            }
            if (state->is_array == 0) {
                result = javan_string_from(state->binary_name);
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return result;
            }
            const char* descriptor = state->binary_name;
            int dimensions = 0;
            while (descriptor[dimensions] == '[') {
                dimensions++;
            }
            const char* component = descriptor + dimensions;
            const char* base_name = NULL;
            char* owned_base_name = NULL;
            switch (component[0]) {
                case 'Z':
                    base_name = "boolean";
                    break;
                case 'B':
                    base_name = "byte";
                    break;
                case 'S':
                    base_name = "short";
                    break;
                case 'C':
                    base_name = "char";
                    break;
                case 'I':
                    base_name = "int";
                    break;
                case 'J':
                    base_name = "long";
                    break;
                case 'F':
                    base_name = "float";
                    break;
                case 'D':
                    base_name = "double";
                    break;
                case 'L': {
                    unsigned long component_length = (unsigned long) strlen(component);
                    if (component_length < 2UL || component[component_length - 1UL] != ';') {
                        javan_panic("unsupported array class metadata");
                    }
                    unsigned long base_length = component_length - 2UL;
                    owned_base_name = (char*) javan_raw_calloc_retry(base_length + 1UL);
                    if (owned_base_name == NULL) {
                        javan_panic("out of memory");
                    }
                    memcpy(owned_base_name, component + 1, base_length);
                    owned_base_name[base_length] = '\\0';
                    base_name = owned_base_name;
                    break;
                }
                default:
                    javan_panic("unsupported array class metadata");
            }
            unsigned long base_name_length = (unsigned long) strlen(base_name);
            unsigned long result_length = base_name_length + ((unsigned long) dimensions * 2UL);
            char* type_name = (char*) javan_raw_calloc_retry(result_length + 1UL);
            if (type_name == NULL) {
                free(owned_base_name);
                javan_panic("out of memory");
            }
            memcpy(type_name, base_name, base_name_length);
            for (int index = 0; index < dimensions; index++) {
                unsigned long offset = base_name_length + ((unsigned long) index * 2UL);
                type_name[offset] = '[';
                type_name[offset + 1UL] = ']';
            }
            type_name[result_length] = '\\0';
            result = javan_string_from(type_name);
            free(type_name);
            free(owned_base_name);
            javan_runtime_lock_leave();
            javan_root_frame_pop(roots);
            return result;
        }

        void* javan_class_package_name(void* class_value) {
            void* class_root = class_value;
            void* result = NULL;
            void** roots[] = {
                (void**) &class_root,
                (void**) &result
            };
            javan_root_frame_push(roots, 2);
            javan_runtime_lock_enter();
            javan_runtime_class_state* state = javan_runtime_class_checked_unlocked(class_root);
            const char* binary_name = state->binary_name;
            if (state->is_array != 0) {
                int dimensions = 0;
                while (binary_name[dimensions] == '[') {
                    dimensions++;
                }
                const char* component = binary_name + dimensions;
                if (component[0] == 'L') {
                    unsigned long component_length = (unsigned long) strlen(component);
                    if (component_length < 2UL || component[component_length - 1UL] != ';') {
                        javan_panic("unsupported array class metadata");
                    }
                    char* component_binary_name = (char*) javan_raw_calloc_retry(component_length - 1UL);
                    if (component_binary_name == NULL) {
                        javan_panic("out of memory");
                    }
                    memcpy(component_binary_name, component + 1, component_length - 2UL);
                    component_binary_name[component_length - 2UL] = '\\0';
                    binary_name = component_binary_name;
                } else {
                    result = javan_string_from("java.lang");
                    javan_runtime_lock_leave();
                    javan_root_frame_pop(roots);
                    return result;
                }
            } else if (javan_runtime_class_is_primitive_exact_type_id(state->exact_type_id) != 0) {
                result = javan_string_from("java.lang");
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return result;
            }
            const char* package_end = strrchr(binary_name, '.');
            if (package_end == NULL) {
                if (binary_name != state->binary_name) {
                    free((void*) binary_name);
                }
                result = javan_string_from("");
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return result;
            }
            unsigned long package_length = (unsigned long) (package_end - binary_name);
            char* package_name = (char*) javan_raw_calloc_retry(package_length + 1UL);
            if (package_name == NULL) {
                if (binary_name != state->binary_name) {
                    free((void*) binary_name);
                }
                javan_panic("out of memory");
            }
            memcpy(package_name, binary_name, package_length);
            package_name[package_length] = '\\0';
            result = javan_string_from(package_name);
            free(package_name);
            if (binary_name != state->binary_name) {
                free((void*) binary_name);
            }
            javan_runtime_lock_leave();
            javan_root_frame_pop(roots);
            return result;
        }

        void* javan_class_simple_name(void* class_value) {
            void* class_root = class_value;
            void* result = NULL;
            void** roots[] = {
                (void**) &class_root,
                (void**) &result
            };
            javan_root_frame_push(roots, 2);
            javan_runtime_lock_enter();
            javan_runtime_class_state* state = javan_runtime_class_checked_unlocked(class_root);
            const char* primitive_name = javan_runtime_class_primitive_type_name(state->exact_type_id);
            if (primitive_name != NULL) {
                result = javan_string_from(primitive_name);
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return result;
            }
            const char* binary_name = state->binary_name;
            int dimensions = 0;
            char* owned_base_name = NULL;
            if (state->is_array != 0) {
                while (binary_name[dimensions] == '[') {
                    dimensions++;
                }
                const char* component = binary_name + dimensions;
                switch (component[0]) {
                    case 'Z':
                        binary_name = "boolean";
                        break;
                    case 'B':
                        binary_name = "byte";
                        break;
                    case 'S':
                        binary_name = "short";
                        break;
                    case 'C':
                        binary_name = "char";
                        break;
                    case 'I':
                        binary_name = "int";
                        break;
                    case 'J':
                        binary_name = "long";
                        break;
                    case 'F':
                        binary_name = "float";
                        break;
                    case 'D':
                        binary_name = "double";
                        break;
                    case 'L': {
                        unsigned long component_length = (unsigned long) strlen(component);
                        if (component_length < 2UL || component[component_length - 1UL] != ';') {
                            javan_panic("unsupported array class metadata");
                        }
                        owned_base_name = (char*) javan_raw_calloc_retry(component_length - 1UL);
                        if (owned_base_name == NULL) {
                            javan_panic("out of memory");
                        }
                        memcpy(owned_base_name, component + 1, component_length - 2UL);
                        owned_base_name[component_length - 2UL] = '\\0';
                        binary_name = owned_base_name;
                        break;
                    }
                    default:
                        javan_panic("unsupported array class metadata");
                }
            }
            const char* simple_name = binary_name;
            const char* package_dot = strrchr(simple_name, '.');
            if (package_dot != NULL) {
                simple_name = package_dot + 1;
            }
            const char* member_dollar = strrchr(simple_name, '$');
            if (member_dollar != NULL) {
                simple_name = member_dollar + 1;
            }
            unsigned long simple_length = (unsigned long) strlen(simple_name);
            unsigned long result_length = simple_length + ((unsigned long) dimensions * 2UL);
            char* rendered = (char*) javan_raw_calloc_retry(result_length + 1UL);
            if (rendered == NULL) {
                free(owned_base_name);
                javan_panic("out of memory");
            }
            memcpy(rendered, simple_name, simple_length);
            for (int index = 0; index < dimensions; index++) {
                unsigned long offset = simple_length + ((unsigned long) index * 2UL);
                rendered[offset] = '[';
                rendered[offset + 1UL] = ']';
            }
            rendered[result_length] = '\\0';
            result = javan_string_from(rendered);
            free(rendered);
            free(owned_base_name);
            javan_runtime_lock_leave();
            javan_root_frame_pop(roots);
            return result;
        }

        void* javan_class_descriptor_string(void* class_value) {
            void* class_root = class_value;
            void* result = NULL;
            void** roots[] = {
                (void**) &class_root,
                (void**) &result
            };
            javan_root_frame_push(roots, 2);
            javan_runtime_lock_enter();
            javan_runtime_class_state* state = javan_runtime_class_checked_unlocked(class_root);
            int primitive_descriptor = javan_runtime_class_primitive_descriptor_char(state->exact_type_id);
            if (primitive_descriptor != 0) {
                char descriptor[2];
                descriptor[0] = (char) primitive_descriptor;
                descriptor[1] = '\\0';
                result = javan_string_from(descriptor);
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return result;
            }
            unsigned long binary_length = (unsigned long) strlen(state->binary_name);
            if (state->is_array != 0) {
                char* descriptor = (char*) javan_raw_calloc_retry(binary_length + 1UL);
                if (descriptor == NULL) {
                    javan_panic("out of memory");
                }
                int in_object_component = 0;
                for (unsigned long index = 0; index < binary_length; index++) {
                    char ch = state->binary_name[index];
                    if (ch == 'L') {
                        in_object_component = 1;
                    } else if (ch == ';') {
                        in_object_component = 0;
                    } else if (in_object_component != 0 && ch == '.') {
                        ch = '/';
                    }
                    descriptor[index] = ch;
                }
                descriptor[binary_length] = '\\0';
                result = javan_string_from(descriptor);
                free(descriptor);
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return result;
            }
            char* descriptor = (char*) javan_raw_calloc_retry(binary_length + 3UL);
            if (descriptor == NULL) {
                javan_panic("out of memory");
            }
            descriptor[0] = 'L';
            for (unsigned long index = 0; index < binary_length; index++) {
                char ch = state->binary_name[index];
                descriptor[index + 1UL] = ch == '.' ? '/' : ch;
            }
            descriptor[binary_length + 1UL] = ';';
            descriptor[binary_length + 2UL] = '\\0';
            result = javan_string_from(descriptor);
            free(descriptor);
            javan_runtime_lock_leave();
            javan_root_frame_pop(roots);
            return result;
        }

        void* javan_class_component_type(void* class_value) {
            void* class_root = class_value;
            void* result = NULL;
            void** roots[] = {
                (void**) &class_root,
                (void**) &result
            };
            javan_root_frame_push(roots, 2);
            javan_runtime_lock_enter();
            javan_runtime_class_state* state = javan_runtime_class_checked_unlocked(class_root);
            if (state->is_array == 0) {
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return NULL;
            }
            result = javan_runtime_class_component_type_from_binary_name(state->binary_name);
            javan_runtime_lock_leave();
            javan_root_frame_pop(roots);
            return result;
        }

        void* javan_class_array_type(void* class_value) {
            void* class_root = class_value;
            void* result = NULL;
            void** roots[] = {
                (void**) &class_root,
                (void**) &result
            };
            javan_root_frame_push(roots, 2);
            javan_runtime_lock_enter();
            javan_runtime_class_state* state = javan_runtime_class_checked_unlocked(class_root);
            if (state->exact_type_id == JAVAN_CLASS_EXACT_PRIMITIVE_VOID) {
                javan_panic("Class.arrayType unsupported for void");
            }
            const char* primitive_array_binary_name = javan_runtime_class_primitive_array_binary_name(state->exact_type_id);
            if (primitive_array_binary_name != NULL) {
                result = javan_runtime_class_from_binary_name(primitive_array_binary_name);
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return result;
            }
            unsigned long binary_length = (unsigned long) strlen(state->binary_name);
            if (state->is_array != 0) {
                char* array_binary_name = (char*) javan_raw_calloc_retry(binary_length + 2UL);
                if (array_binary_name == NULL) {
                    javan_panic("out of memory");
                }
                array_binary_name[0] = '[';
                memcpy(array_binary_name + 1, state->binary_name, binary_length + 1UL);
                result = javan_runtime_class_from_binary_name(array_binary_name);
                free(array_binary_name);
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return result;
            }
            char* array_binary_name = (char*) javan_raw_calloc_retry(binary_length + 4UL);
            if (array_binary_name == NULL) {
                javan_panic("out of memory");
            }
            array_binary_name[0] = '[';
            array_binary_name[1] = 'L';
            memcpy(array_binary_name + 2, state->binary_name, binary_length);
            array_binary_name[binary_length + 2UL] = ';';
            array_binary_name[binary_length + 3UL] = '\\0';
            result = javan_runtime_class_from_binary_name(array_binary_name);
            free(array_binary_name);
            javan_runtime_lock_leave();
            javan_root_frame_pop(roots);
            return result;
        }

        int javan_class_exact_type_id(void* class_value) {
            javan_runtime_lock_enter();
            int result = javan_runtime_class_checked_unlocked(class_value)->exact_type_id;
            javan_runtime_lock_leave();
            return result;
        }

        """;

    private static final String SOURCE_HEAP_ALLOC_EXECUTOR = """
        static javan_object_list* javan_list_new_with_capacity(int capacity, int immutable);
        static javan_object_list* javan_list_new_view(javan_object_list* backing, int immutable, int view_flags);
        static javan_object_list* javan_list_checked(void* value);
        static void javan_list_append_raw(javan_object_list* list, void* value);
        int javan_hashset_add_all(void* value, void* collection);
        int javan_set_add(void* value, void* element);
        void* javan_virtual_thread_executor_from_factory(void* value);
        void javan_atomic_boolean_init(void* value, int initial_value);
        void javan_atomic_reference_init(void* value, void* initial_value);
        void javan_atomic_integer_init(void* value, int initial_value);
        void javan_atomic_long_init(void* value, long long initial_value);
        void javan_scheduled_thread_pool_executor_init(void* value, int core_pool_size);
        void javan_scheduled_thread_pool_executor_init_full(void* value, int core_pool_size, void* thread_factory, void* rejected_execution_handler);

        void* javan_virtual_thread_executor_new(void) {
            void* factory_value = NULL;
            void* executor_value = NULL;
            void** roots[] = {
                (void**) &factory_value,
                (void**) &executor_value
            };
            javan_root_frame_push(roots, 2);
            factory_value = javan_virtual_thread_name_state_new(
                JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_FACTORY,
                JAVAN_VIRTUAL_THREAD_FACTORY_MAGIC
            );
            executor_value = javan_virtual_thread_executor_from_factory(factory_value);
            javan_root_frame_pop(roots);
            return executor_value;
        }

        void* javan_virtual_thread_executor_from_factory(void* value) {
            void* factory_root = value;
            void* list_value = NULL;
            void* executor_value = NULL;
            void** roots[] = {
                (void**) &factory_root,
                (void**) &list_value,
                (void**) &executor_value
            };
            javan_root_frame_push(roots, 3);
            javan_virtual_thread_factory_checked(factory_root);
            list_value = javan_list_new_with_capacity(0, 0);
            executor_value = javan_alloc(sizeof(javan_virtual_thread_executor_state));
            javan_virtual_thread_executor_state* state = (javan_virtual_thread_executor_state*) executor_value;
            state->magic = JAVAN_VIRTUAL_THREAD_EXECUTOR_MAGIC;
            state->closed = 0;
            state->reserved0 = 0;
            state->reserved1 = 0;
            state->factory = factory_root;
            state->threads = (javan_object_list*) list_value;
            javan_update_runtime_allocation_kind(executor_value, JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_EXECUTOR);
            javan_root_frame_pop(roots);
            return executor_value;
        }

        void* javan_scheduled_thread_pool_executor_new(void) {
            void* list_value = NULL;
            void* executor_value = NULL;
            void** roots[] = {
                (void**) &list_value,
                (void**) &executor_value
            };
            javan_root_frame_push(roots, 2);
            list_value = javan_list_new_with_capacity(0, 0);
            executor_value = javan_alloc(sizeof(javan_scheduled_thread_pool_executor_state));
            javan_scheduled_thread_pool_executor_state* state = (javan_scheduled_thread_pool_executor_state*) executor_value;
            state->magic = JAVAN_SCHEDULED_THREAD_POOL_EXECUTOR_MAGIC;
            state->core_pool_size = 0;
            state->closed = 0;
            state->reserved0 = 0;
            state->thread_factory = NULL;
            state->rejected_execution_handler = NULL;
            state->threads = (javan_object_list*) list_value;
            javan_update_runtime_allocation_kind(executor_value, JAVAN_RUNTIME_KIND_SCHEDULED_THREAD_POOL_EXECUTOR);
            javan_root_frame_pop(roots);
            return executor_value;
        }

        static javan_scheduled_thread_pool_executor_state* javan_scheduled_thread_pool_executor_state_for_init(void* value) {
            if (value == NULL) {
                javan_panic("unsupported scheduled thread pool executor");
            }
            struct javan_object_header* header = javan_generated_object_header(value);
            if (header == NULL) {
                return javan_scheduled_thread_pool_executor_checked(value);
            }
            if (header->_javan_runtime_state == NULL) {
                void* owner_root = value;
                void* state_value = NULL;
                void** roots[] = {
                    (void**) &owner_root,
                    (void**) &state_value
                };
                javan_root_frame_push(roots, 2);
                state_value = javan_scheduled_thread_pool_executor_new();
                javan_generated_object_attach_runtime_state(owner_root, state_value, JAVAN_RUNTIME_KIND_SCHEDULED_THREAD_POOL_EXECUTOR);
                javan_root_frame_pop(roots);
            }
            return javan_scheduled_thread_pool_executor_checked(value);
        }

        void* javan_atomic_long_new(void) {
            void* value = javan_alloc(sizeof(javan_atomic_long_state));
            javan_atomic_long_state* state = (javan_atomic_long_state*) value;
            state->magic = JAVAN_ATOMIC_LONG_MAGIC;
            state->reserved0 = 0;
            state->value = 0LL;
            javan_update_runtime_allocation_kind(value, JAVAN_RUNTIME_KIND_ATOMIC_LONG);
            return value;
        }

        void* javan_secure_random_new(void) {
            void* value = javan_alloc(sizeof(javan_secure_random_state));
            javan_secure_random_state* state = (javan_secure_random_state*) value;
            state->magic = JAVAN_SECURE_RANDOM_MAGIC;
            state->reserved0 = 0;
            javan_update_runtime_allocation_kind(value, JAVAN_RUNTIME_KIND_SECURE_RANDOM);
            return value;
        }

        void javan_scheduled_thread_pool_executor_init(void* value, int core_pool_size) {
            if (core_pool_size < 0) {
                javan_panic("negative scheduled thread pool core size");
            }
            javan_scheduled_thread_pool_executor_state* state = javan_scheduled_thread_pool_executor_state_for_init(value);
            state->core_pool_size = core_pool_size;
            state->closed = 0;
            state->thread_factory = NULL;
            state->rejected_execution_handler = NULL;
        }

        void javan_scheduled_thread_pool_executor_init_full(
            void* value,
            int core_pool_size,
            void* thread_factory,
            void* rejected_execution_handler
        ) {
            if (core_pool_size < 0) {
                javan_panic("negative scheduled thread pool core size");
            }
            javan_scheduled_thread_pool_executor_state* state = javan_scheduled_thread_pool_executor_state_for_init(value);
            state->core_pool_size = core_pool_size;
            state->closed = 0;
            state->thread_factory = thread_factory;
            state->rejected_execution_handler = rejected_execution_handler;
        }

        static long long javan_time_unit_to_nanos(void* unit, long long value);

        void javan_virtual_thread_executor_execute(void* value, void* runnable) {
            void* executor_root = value;
            void* runnable_root = runnable;
            void* thread_value = NULL;
            void** roots[] = {
                (void**) &executor_root,
                (void**) &runnable_root,
                (void**) &thread_value
            };
            javan_root_frame_push(roots, 3);
            javan_virtual_thread_executor_state* state = javan_virtual_thread_executor_checked(executor_root);
            if (state->closed != 0) {
                javan_panic("virtual thread executor is closed");
            }
            javan_profile_executor_execute_calls_value++;
            javan_virtual_thread_factory_new_thread_into(&thread_value, state->factory, runnable_root);
            javan_thread_start(thread_value);
            javan_list_append_raw(state->threads, thread_value);
            javan_root_frame_pop(roots);
        }

        void javan_virtual_thread_executor_submit_into(void** result, void* value, void* runnable) {
            if (result == NULL) {
                javan_panic("invalid virtual thread executor submit result");
            }
            javan_runtime_lock_enter();
            *result = NULL;
            javan_runtime_lock_leave();
            void* executor_root = value;
            void* runnable_root = runnable;
            void** roots[] = {
                (void**) &executor_root,
                (void**) &runnable_root,
                result
            };
            javan_root_frame_push(roots, 3);
            javan_virtual_thread_executor_state* state = javan_virtual_thread_executor_checked(executor_root);
            if (state->closed != 0) {
                javan_panic("virtual thread executor is closed");
            }
            javan_profile_executor_execute_calls_value++;
            javan_virtual_thread_factory_new_thread_into(result, state->factory, runnable_root);
            javan_thread_start(*result);
            javan_list_append_raw(state->threads, *result);
            javan_root_frame_pop(roots);
        }

        void* javan_virtual_thread_executor_submit(void* value, void* runnable) {
            void* result = NULL;
            javan_virtual_thread_executor_submit_into(&result, value, runnable);
            return result;
        }

        void javan_virtual_thread_executor_shutdown(void* value) {
            javan_virtual_thread_executor_checked(value)->closed = 1;
        }

        int javan_virtual_thread_executor_await_termination(void* value, long long timeout, void* unit) {
            javan_virtual_thread_executor_state* state = javan_virtual_thread_executor_checked(value);
            long long timeout_nanos = javan_time_unit_to_nanos(unit, timeout);
            long long deadline = javan_system_nano_time() + timeout_nanos;
            while (1) {
                int all_done = 1;
                if (state->threads != NULL && state->threads->values != NULL) {
                    for (int index = 0; index < state->threads->length; index++) {
                        void* thread_value = state->threads->values[index];
                        if (thread_value != NULL && javan_thread_is_alive(thread_value) != 0) {
                            all_done = 0;
                            break;
                        }
                    }
                }
                if (all_done != 0) {
                    return 1;
                }
                if (javan_system_nano_time() >= deadline) {
                    return 0;
                }
                javan_sleep_micros(5000UL);
            }
        }

        void* javan_virtual_thread_executor_shutdown_now(void* value) {
            void* executor_root = value;
            void* result = NULL;
            void** roots[] = {
                (void**) &executor_root,
                (void**) &result
            };
            javan_root_frame_push(roots, 2);
            javan_virtual_thread_executor_state* state = javan_virtual_thread_executor_checked(executor_root);
            state->closed = 1;
            result = javan_list_new_with_capacity(0, 0);
            if (state->threads != NULL && state->threads->values != NULL) {
                for (int index = 0; index < state->threads->length; index++) {
                    void* thread_value = state->threads->values[index];
                    if (thread_value != NULL && javan_thread_is_alive(thread_value) != 0) {
                        javan_thread_interrupt(thread_value);
                    }
                }
            }
            javan_root_frame_pop(roots);
            return result;
        }

        void javan_virtual_thread_executor_close(void* value) {
            javan_virtual_thread_executor_state* state = javan_virtual_thread_executor_checked(value);
            state->closed = 1;
            if (state->threads == NULL || state->threads->length <= 0 || state->threads->values == NULL) {
                return;
            }
            for (int index = 0; index < state->threads->length; index++) {
                void* thread_value = state->threads->values[index];
                if (thread_value != NULL) {
                    javan_thread_join(thread_value);
                }
            }
        }

        """;

    private static final String SOURCE_HEAP_ALLOC_DATE_TIME = """
        static javan_datetime_formatter_state* javan_datetime_formatter_checked(void* value) {
            if (javan_registered_type_id(value) != JAVAN_TYPE_JAVA_TIME_FORMAT_DATE_TIME_FORMATTER) {
                javan_panic("unsupported date-time formatter");
            }
            javan_datetime_formatter_state* state = (javan_datetime_formatter_state*) value;
            if (state->magic != JAVAN_DATE_TIME_FORMATTER_MAGIC
                || state->builtin_kind < JAVAN_DATE_TIME_FORMATTER_ISO_ZONED_DATE_TIME
                || state->builtin_kind > JAVAN_DATE_TIME_FORMATTER_DATE_TO_STRING) {
                javan_panic("unsupported date-time formatter");
            }
            return state;
        }

        static javan_datetime_formatter_builder_state* javan_datetime_formatter_builder_checked(void* value) {
            if (javan_registered_type_id(value) != JAVAN_TYPE_JAVA_TIME_FORMAT_DATE_TIME_FORMATTER_BUILDER) {
                javan_panic("unsupported date-time formatter builder");
            }
            javan_datetime_formatter_builder_state* state = (javan_datetime_formatter_builder_state*) value;
            if (state->magic != JAVAN_DATE_TIME_FORMATTER_BUILDER_MAGIC
                || state->stage < JAVAN_DATE_TIME_BUILDER_STAGE_NEW
                || state->stage > JAVAN_DATE_TIME_BUILDER_STAGE_PATTERN_TAIL) {
                javan_panic("unsupported date-time formatter builder");
            }
            return state;
        }

        static javan_text_style_state* javan_text_style_checked(void* value) {
            if (javan_registered_type_id(value) != JAVAN_TYPE_JAVA_TIME_FORMAT_TEXT_STYLE) {
                javan_panic("unsupported text style");
            }
            javan_text_style_state* state = (javan_text_style_state*) value;
            if (state->magic != JAVAN_TEXT_STYLE_MAGIC || state->style_kind != JAVAN_DATE_TIME_TEXT_STYLE_SHORT) {
                javan_panic("unsupported text style");
            }
            return state;
        }

        static javan_locale_state* javan_locale_checked(void* value) {
            if (javan_registered_type_id(value) != JAVAN_TYPE_JAVA_UTIL_LOCALE) {
                javan_panic("unsupported locale");
            }
            javan_locale_state* state = (javan_locale_state*) value;
            if (state->magic != JAVAN_LOCALE_MAGIC
                || (state->locale_kind != JAVAN_LOCALE_ENGLISH && state->locale_kind != JAVAN_LOCALE_ROOT)) {
                javan_panic("unsupported locale");
            }
            return state;
        }

        static javan_charset_state* javan_charset_utf8_checked(void* value) {
            if (value == NULL
                || value != javan_charset_utf8_value
                || javan_registered_type_id(value) != JAVAN_TYPE_JAVA_NIO_CHARSET_CHARSET) {
                javan_panic("unsupported charset; only StandardCharsets.UTF_8 is supported");
            }
            javan_charset_state* state = (javan_charset_state*) value;
            if (state->magic != JAVAN_CHARSET_MAGIC || state->charset_kind != JAVAN_CHARSET_UTF8) {
                javan_panic("unsupported charset; only StandardCharsets.UTF_8 is supported");
            }
            return state;
        }

        void* javan_datetime_formatter_builtin(int kind) {
            if (kind < JAVAN_DATE_TIME_FORMATTER_ISO_ZONED_DATE_TIME || kind > JAVAN_DATE_TIME_FORMATTER_DATE_TO_STRING) {
                javan_panic("unsupported date-time formatter builtin");
            }
            javan_datetime_formatter_state* state = (javan_datetime_formatter_state*) javan_alloc(sizeof(javan_datetime_formatter_state));
            state->magic = JAVAN_DATE_TIME_FORMATTER_MAGIC;
            state->builtin_kind = kind;
            state->reserved0 = 0;
            state->reserved1 = 0;
            javan_register_object((void*) state, JAVAN_TYPE_JAVA_TIME_FORMAT_DATE_TIME_FORMATTER);
            return (void*) state;
        }

        void* javan_datetime_formatter_builder_new(void) {
            javan_datetime_formatter_builder_state* state = (javan_datetime_formatter_builder_state*) javan_alloc(sizeof(javan_datetime_formatter_builder_state));
            state->magic = JAVAN_DATE_TIME_FORMATTER_BUILDER_MAGIC;
            state->stage = JAVAN_DATE_TIME_BUILDER_STAGE_NEW;
            state->reserved0 = 0;
            state->reserved1 = 0;
            javan_register_object((void*) state, JAVAN_TYPE_JAVA_TIME_FORMAT_DATE_TIME_FORMATTER_BUILDER);
            return (void*) state;
        }

        void* javan_text_style_short(void) {
            javan_text_style_state* state = (javan_text_style_state*) javan_alloc(sizeof(javan_text_style_state));
            state->magic = JAVAN_TEXT_STYLE_MAGIC;
            state->style_kind = JAVAN_DATE_TIME_TEXT_STYLE_SHORT;
            state->reserved0 = 0;
            state->reserved1 = 0;
            javan_register_object((void*) state, JAVAN_TYPE_JAVA_TIME_FORMAT_TEXT_STYLE);
            return (void*) state;
        }

        static void* javan_locale_singleton(void** slot, int kind) {
            javan_runtime_lock_enter();
            if (*slot != NULL) {
                void* value = *slot;
                javan_runtime_lock_leave();
                return value;
            }
            javan_locale_state* state = (javan_locale_state*) javan_alloc(sizeof(javan_locale_state));
            state->magic = JAVAN_LOCALE_MAGIC;
            state->locale_kind = kind;
            state->reserved0 = 0;
            state->reserved1 = 0;
            javan_register_object((void*) state, JAVAN_TYPE_JAVA_UTIL_LOCALE);
            *slot = (void*) state;
            (void) javan_object_handle_new((void*) state);
            javan_runtime_lock_leave();
            return *slot;
        }

        void* javan_locale_english(void) {
            return javan_locale_singleton(&javan_locale_english_value, JAVAN_LOCALE_ENGLISH);
        }

        void* javan_locale_root(void) {
            return javan_locale_singleton(&javan_locale_root_value, JAVAN_LOCALE_ROOT);
        }

        void* javan_charset_name_java(void* charset) {
            if (charset == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            (void) javan_charset_utf8_checked(charset);
            return (void*) "UTF-8";
        }

        void* javan_standard_charset_utf8(void) {
            javan_runtime_lock_enter();
            if (javan_charset_utf8_value != NULL) {
                void* value = javan_charset_utf8_value;
                javan_runtime_lock_leave();
                return value;
            }
            javan_charset_state* state = (javan_charset_state*) javan_alloc(sizeof(javan_charset_state));
            state->magic = JAVAN_CHARSET_MAGIC;
            state->charset_kind = JAVAN_CHARSET_UTF8;
            state->reserved0 = 0;
            state->reserved1 = 0;
            javan_register_object((void*) state, JAVAN_TYPE_JAVA_NIO_CHARSET_CHARSET);
            javan_charset_utf8_value = (void*) state;
            (void) javan_object_handle_new((void*) state);
            javan_runtime_lock_leave();
            return javan_charset_utf8_value;
        }

        void* javan_datetime_formatter_builder_parse_case_insensitive(void* value) {
            javan_datetime_formatter_builder_state* state = javan_datetime_formatter_builder_checked(value);
            if (state->stage != JAVAN_DATE_TIME_BUILDER_STAGE_NEW) {
                javan_panic("unsupported date-time formatter builder flow");
            }
            state->stage = JAVAN_DATE_TIME_BUILDER_STAGE_CASE_INSENSITIVE;
            return value;
        }

        void* javan_datetime_formatter_builder_append_pattern(void* value, void* pattern) {
            javan_datetime_formatter_builder_state* state = javan_datetime_formatter_builder_checked(value);
            const char* text = (const char*) javan_printable_object_string(pattern);
            if (text == NULL) {
                javan_panic("unsupported date-time formatter pattern");
            }
            if (state->stage == JAVAN_DATE_TIME_BUILDER_STAGE_CASE_INSENSITIVE
                && strcmp(text, "EEE MMM dd HH:mm:ss") == 0) {
                state->stage = JAVAN_DATE_TIME_BUILDER_STAGE_PATTERN_HEAD;
                return value;
            }
            if (state->stage == JAVAN_DATE_TIME_BUILDER_STAGE_ZONE_TEXT
                && strcmp(text, " yyyy") == 0) {
                state->stage = JAVAN_DATE_TIME_BUILDER_STAGE_PATTERN_TAIL;
                return value;
            }
            javan_panic("unsupported date-time formatter pattern");
            return NULL;
        }

        void* javan_datetime_formatter_builder_append_zone_text(void* value, void* style) {
            javan_datetime_formatter_builder_state* state = javan_datetime_formatter_builder_checked(value);
            javan_text_style_checked(style);
            if (state->stage != JAVAN_DATE_TIME_BUILDER_STAGE_PATTERN_HEAD) {
                javan_panic("unsupported date-time formatter builder flow");
            }
            state->stage = JAVAN_DATE_TIME_BUILDER_STAGE_ZONE_TEXT;
            return value;
        }

        void* javan_datetime_formatter_builder_to_formatter(void* value, void* locale) {
            javan_datetime_formatter_builder_state* state = javan_datetime_formatter_builder_checked(value);
            javan_locale_checked(locale);
            if (state->stage != JAVAN_DATE_TIME_BUILDER_STAGE_PATTERN_TAIL) {
                javan_panic("unsupported date-time formatter builder flow");
            }
            return javan_datetime_formatter_builtin(JAVAN_DATE_TIME_FORMATTER_DATE_TO_STRING);
        }

        """;

    private static final String SOURCE_HEAP_ALLOC_TAIL = """
        void javan_thread_new_into(void** result) {
            if (result == NULL) {
                javan_panic("invalid Thread result");
            }
            javan_runtime_lock_enter();
            *result = NULL;
            void** javan_thread_new_roots[] = { result };
            javan_root_frame_push(javan_thread_new_roots, 1);
            javan_thread* object = (javan_thread*) javan_alloc_rooted(sizeof(javan_thread), result);
            object->interrupted = 0;
            object->started = 0;
            object->completed = 0;
            object->future_cancelled = 0;
            object->virtual_thread = 0;
            object->inherit_inheritable_thread_locals = 1;
            object->daemon = 0;
            object->priority = 5;
            object->park_permit = 0;
            object->schedule_mode = 0;
            object->scheduled_first_run_started = 0;
            object->native_task = 0;
            object->id = javan_thread_next_id();
            object->name = NULL;
            object->scheduled_initial_delay_nanos = 0LL;
            object->scheduled_period_nanos = 0LL;
            #if defined(_WIN32)
            object->native_handle = NULL;
            InitializeConditionVariable(&object->native_completion_cond);
            InitializeSRWLock(&object->native_completion_lock);
            object->native_completion_signaled = 0;
            #else
            if (pthread_mutex_init(&object->native_completion_mutex, NULL) != 0) {
                javan_panic("unable to initialize thread completion mutex");
            }
            if (pthread_cond_init(&object->native_completion_cond, NULL) != 0) {
                pthread_mutex_destroy(&object->native_completion_mutex);
                javan_panic("unable to initialize thread completion condition");
            }
            object->native_completion_signaled = 0;
            object->native_sync_initialized = 1;
            #endif
            object->throwable_state = NULL;
            object->target = NULL;
            object->scheduled_executor = NULL;
            object->thread_locals = NULL;
            if (javan_current_thread_value != NULL) {
                object->priority = ((javan_thread*) javan_current_thread_value)->priority;
            }
            javan_register_object((void*) object, JAVAN_TYPE_JAVA_LANG_THREAD);
            object->name = javan_thread_copy_default_platform_name();
            javan_profile_platform_thread_objects_created_value++;
            javan_root_frame_pop(javan_thread_new_roots);
            javan_runtime_lock_leave();
        }

        void* javan_thread_new(void) {
            void* result = NULL;
            javan_thread_new_into(&result);
            return result;
        }

        void javan_thread_new_virtual_into(void** result) {
            if (result == NULL) {
                javan_panic("invalid virtual Thread result");
            }
            javan_runtime_lock_enter();
            *result = NULL;
            javan_runtime_lock_leave();
            void** javan_thread_new_virtual_roots[] = { result };
            javan_root_frame_push(javan_thread_new_virtual_roots, 1);
            javan_runtime_lock_enter();
            javan_thread_new_into(result);
            javan_thread* object = (javan_thread*) *result;
            object->virtual_thread = 1;
            object->name = javan_thread_copy_default_virtual_name();
            if (javan_profile_platform_thread_objects_created_value > 0) {
                javan_profile_platform_thread_objects_created_value--;
            }
            javan_profile_virtual_thread_objects_created_value++;
            javan_runtime_lock_leave();
            javan_root_frame_pop(javan_thread_new_virtual_roots);
        }

        void* javan_thread_new_virtual(void) {
            void* result = NULL;
            javan_thread_new_virtual_into(&result);
            return result;
        }

        static void* javan_thread_local_new_with_inheritance(int inheritable) {
            javan_thread_local* object = (javan_thread_local*) javan_alloc(sizeof(javan_thread_local));
            object->inheritable = inheritable == 0 ? 0 : 1;
            javan_register_object(
                (void*) object,
                inheritable == 0 ? JAVAN_TYPE_JAVA_LANG_THREAD_LOCAL : JAVAN_TYPE_JAVA_LANG_INHERITABLE_THREAD_LOCAL
            );
            return object;
        }

        void* javan_thread_local_new(void) {
            return javan_thread_local_new_with_inheritance(0);
        }

        void* javan_inheritable_thread_local_new(void) {
            return javan_thread_local_new_with_inheritance(1);
        }

        void* javan_integer_value_of(int value) {
            javan_boxed_int* object = (javan_boxed_int*) javan_alloc(sizeof(javan_boxed_int));
            object->value = value;
            javan_register_object((void*) object, JAVAN_TYPE_JAVA_LANG_INTEGER);
            return object;
        }

        static void javan_release_thread_native_state(javan_thread* thread) {
            if (thread == NULL) {
                return;
            }
            #if defined(_WIN32)
            thread->native_handle = NULL;
            #else
            if (thread->native_sync_initialized != 0) {
                pthread_cond_destroy(&thread->native_completion_cond);
                pthread_mutex_destroy(&thread->native_completion_mutex);
                thread->native_sync_initialized = 0;
            }
            #endif
        }

        int javan_integer_int_value(void* value) {
            if (javan_registered_type_id(value) != JAVAN_TYPE_JAVA_LANG_INTEGER) {
                javan_panic("not an Integer");
            }
            return ((javan_boxed_int*) value)->value;
        }

        void* javan_long_value_of(long long value) {
            javan_boxed_long* object = (javan_boxed_long*) javan_alloc(sizeof(javan_boxed_long));
            object->value = value;
            javan_register_object((void*) object, JAVAN_TYPE_JAVA_LANG_LONG);
            return object;
        }

        long long javan_long_long_value(void* value) {
            if (javan_registered_type_id(value) != JAVAN_TYPE_JAVA_LANG_LONG) {
                javan_panic("not a Long");
            }
            return ((javan_boxed_long*) value)->value;
        }

        void* javan_float_value_of(float value) {
            javan_boxed_float* object = (javan_boxed_float*) javan_alloc(sizeof(javan_boxed_float));
            object->value = value;
            javan_register_object((void*) object, JAVAN_TYPE_JAVA_LANG_FLOAT);
            return object;
        }

        float javan_float_float_value(void* value) {
            if (javan_registered_type_id(value) != JAVAN_TYPE_JAVA_LANG_FLOAT) {
                javan_panic("not a Float");
            }
            return ((javan_boxed_float*) value)->value;
        }

        float javan_float_int_bits_to_float(int value) {
            float result;
            memcpy(&result, &value, sizeof(float));
            return result;
        }

        int javan_float_to_raw_int_bits(float value) {
            uint32_t bits;
            int result;
            memcpy(&bits, &value, sizeof(bits));
            memcpy(&result, &bits, sizeof(result));
            return result;
        }

        int javan_float_to_int_bits(float value) {
            uint32_t bits;
            int result;
            memcpy(&bits, &value, sizeof(bits));
            if ((bits & UINT32_C(0x7f800000)) == UINT32_C(0x7f800000)
                && (bits & UINT32_C(0x007fffff)) != 0) bits = UINT32_C(0x7fc00000);
            memcpy(&result, &bits, sizeof(result));
            return result;
        }

        int javan_float_is_finite(float value) {
            const unsigned int bits = (unsigned int) javan_float_to_raw_int_bits(value);
            return (bits & 0x7f800000U) != 0x7f800000U;
        }

        int javan_float_is_nan(float value) {
            const uint32_t bits = (uint32_t) javan_float_to_raw_int_bits(value);
            return (bits & UINT32_C(0x7fffffff)) > UINT32_C(0x7f800000);
        }

        int javan_float_is_infinite(float value) {
            const uint32_t bits = (uint32_t) javan_float_to_raw_int_bits(value);
            return (bits & UINT32_C(0x7fffffff)) == UINT32_C(0x7f800000);
        }

        void* javan_double_value_of(double value) {
            javan_boxed_double* object = (javan_boxed_double*) javan_alloc(sizeof(javan_boxed_double));
            object->value = value;
            javan_register_object((void*) object, JAVAN_TYPE_JAVA_LANG_DOUBLE);
            return object;
        }

        double javan_double_double_value(void* value) {
            if (javan_registered_type_id(value) != JAVAN_TYPE_JAVA_LANG_DOUBLE) {
                javan_panic("not a Double");
            }
            return ((javan_boxed_double*) value)->value;
        }

        double javan_double_long_bits_to_double(long long value) {
            double result;
            memcpy(&result, &value, sizeof(double));
            return result;
        }

        long long javan_double_to_raw_long_bits(double value) {
            long long result;
            memcpy(&result, &value, sizeof(result));
            return result;
        }

        long long javan_double_to_long_bits(double value) {
            uint64_t bits;
            long long result;
            memcpy(&bits, &value, sizeof(bits));
            if ((bits & UINT64_C(0x7ff0000000000000)) == UINT64_C(0x7ff0000000000000)
                && (bits & UINT64_C(0x000fffffffffffff)) != 0) bits = UINT64_C(0x7ff8000000000000);
            memcpy(&result, &bits, sizeof(result));
            return result;
        }

        int javan_double_is_finite(double value) {
            uint64_t bits;
            memcpy(&bits, &value, sizeof(bits));
            return (bits & UINT64_C(0x7ff0000000000000)) != UINT64_C(0x7ff0000000000000);
        }

        int javan_double_is_nan(double value) {
            uint64_t bits;
            memcpy(&bits, &value, sizeof(bits));
            return (bits & UINT64_C(0x7fffffffffffffff)) > UINT64_C(0x7ff0000000000000);
        }

        int javan_double_is_infinite(double value) {
            uint64_t bits;
            memcpy(&bits, &value, sizeof(bits));
            return (bits & UINT64_C(0x7fffffffffffffff)) == UINT64_C(0x7ff0000000000000);
        }

        void* javan_boolean_value_of(int value) {
            javan_boxed_boolean* object = (javan_boxed_boolean*) javan_alloc(sizeof(javan_boxed_boolean));
            object->value = value != 0 ? 1 : 0;
            javan_register_object((void*) object, JAVAN_TYPE_JAVA_LANG_BOOLEAN);
            return object;
        }

        int javan_boolean_boolean_value(void* value) {
            if (javan_registered_type_id(value) != JAVAN_TYPE_JAVA_LANG_BOOLEAN) {
                javan_panic("not a Boolean");
            }
            return ((javan_boxed_boolean*) value)->value;
        }

        void* javan_byte_value_of(int value) {
            javan_boxed_byte* object = (javan_boxed_byte*) javan_alloc(sizeof(javan_boxed_byte));
            object->value = (signed char) value;
            javan_register_object((void*) object, JAVAN_TYPE_JAVA_LANG_BYTE);
            return object;
        }

        int javan_byte_byte_value(void* value) {
            if (javan_registered_type_id(value) != JAVAN_TYPE_JAVA_LANG_BYTE) {
                javan_panic("not a Byte");
            }
            return ((javan_boxed_byte*) value)->value;
        }

        void* javan_short_value_of(int value) {
            javan_boxed_short* object = (javan_boxed_short*) javan_alloc(sizeof(javan_boxed_short));
            object->value = (short) value;
            javan_register_object((void*) object, JAVAN_TYPE_JAVA_LANG_SHORT);
            return object;
        }

        int javan_short_short_value(void* value) {
            if (javan_registered_type_id(value) != JAVAN_TYPE_JAVA_LANG_SHORT) {
                javan_panic("not a Short");
            }
            return ((javan_boxed_short*) value)->value;
        }

        void* javan_character_value_of(int value) {
            javan_boxed_character* object = (javan_boxed_character*) javan_alloc(sizeof(javan_boxed_character));
            object->value = value & 0xFFFF;
            javan_register_object((void*) object, JAVAN_TYPE_JAVA_LANG_CHARACTER);
            return object;
        }

        int javan_character_char_value(void* value) {
            if (javan_registered_type_id(value) != JAVAN_TYPE_JAVA_LANG_CHARACTER) {
                javan_panic("not a Character");
            }
            return ((javan_boxed_character*) value)->value;
        }

        static int javan_float_to_int(float value) {
            if (value != value) {
                return 0;
            }
            if (value >= 2147483647.0f) {
                return 2147483647;
            }
            if (value <= -2147483648.0f) {
                return (-2147483647 - 1);
            }
            return (int) value;
        }

        int javan_double_to_int(double value) {
            if (value != value) {
                return 0;
            }
            if (value >= 2147483647.0) {
                return 2147483647;
            }
            if (value <= -2147483648.0) {
                return (-2147483647 - 1);
            }
            return (int) value;
        }

        long long javan_double_to_long(double value) {
            if (value != value) {
                return 0LL;
            }
            if (value >= 0x1p63) {
                return LLONG_MAX;
            }
            if (value <= -0x1p63) {
                return LLONG_MIN;
            }
            return (long long) value;
        }

        static int javan_number_type_id(void* value) {
            int type_id = javan_registered_type_id(value);
            if (type_id == 0) {
                javan_allocation_metadata snapshot;
                if (javan_find_allocation(value, &snapshot) != 0) {
                    type_id = javan_runtime_class_type_id_for_runtime_kind(snapshot.runtime_kind);
                }
            }
            return type_id;
        }

        int javan_is_supported_number(void* value) {
            int type_id = javan_number_type_id(value);
            return javan_runtime_is_number_type_id(type_id);
        }

        int javan_number_int_value(void* value) {
            int type_id = javan_number_type_id(value);
            if (type_id == JAVAN_TYPE_JAVA_LANG_INTEGER) {
                return javan_integer_int_value(value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_LONG) {
                return javan_l2i(javan_long_long_value(value));
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_FLOAT) {
                return javan_float_to_int(javan_float_float_value(value));
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_DOUBLE) {
                return javan_double_to_int(javan_double_double_value(value));
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_BYTE) {
                return javan_byte_byte_value(value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_SHORT) {
                return javan_short_short_value(value);
            }
            if (type_id == JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_INTEGER) {
                return javan_atomic_integer_get(value);
            }
            if (type_id == JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_LONG) {
                return javan_l2i(javan_atomic_long_get(value));
            }
            javan_panic("not a supported Number");
            return 0;
        }

        long long javan_number_long_value(void* value) {
            int type_id = javan_number_type_id(value);
            if (type_id == JAVAN_TYPE_JAVA_LANG_INTEGER) {
                return (long long) javan_integer_int_value(value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_LONG) {
                return javan_long_long_value(value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_FLOAT) {
                return javan_double_to_long((double) javan_float_float_value(value));
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_DOUBLE) {
                return javan_double_to_long(javan_double_double_value(value));
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_BYTE) {
                return (long long) javan_byte_byte_value(value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_SHORT) {
                return (long long) javan_short_short_value(value);
            }
            if (type_id == JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_INTEGER) {
                return (long long) javan_atomic_integer_get(value);
            }
            if (type_id == JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_LONG) {
                return javan_atomic_long_get(value);
            }
            javan_panic("not a supported Number");
            return 0LL;
        }

        float javan_number_float_value(void* value) {
            int type_id = javan_number_type_id(value);
            if (type_id == JAVAN_TYPE_JAVA_LANG_INTEGER) {
                return javan_l2f((long long) javan_integer_int_value(value));
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_LONG) {
                return javan_l2f(javan_long_long_value(value));
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_FLOAT) {
                return javan_float_float_value(value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_DOUBLE) {
                return javan_d2f(javan_double_double_value(value));
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_BYTE) {
                return javan_l2f((long long) javan_byte_byte_value(value));
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_SHORT) {
                return javan_l2f((long long) javan_short_short_value(value));
            }
            if (type_id == JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_INTEGER) {
                return javan_l2f((long long) javan_atomic_integer_get(value));
            }
            if (type_id == JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_LONG) {
                return javan_l2f(javan_atomic_long_get(value));
            }
            javan_panic("not a supported Number");
            return 0.0f;
        }

        double javan_number_double_value(void* value) {
            int type_id = javan_number_type_id(value);
            if (type_id == JAVAN_TYPE_JAVA_LANG_INTEGER) {
                return (double) javan_integer_int_value(value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_LONG) {
                return javan_l2d(javan_long_long_value(value));
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_FLOAT) {
                return javan_f2d(javan_float_float_value(value));
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_DOUBLE) {
                return javan_double_double_value(value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_BYTE) {
                return (double) javan_byte_byte_value(value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_SHORT) {
                return (double) javan_short_short_value(value);
            }
            if (type_id == JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_INTEGER) {
                return (double) javan_atomic_integer_get(value);
            }
            if (type_id == JAVAN_TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_LONG) {
                return javan_l2d(javan_atomic_long_get(value));
            }
            javan_panic("not a supported Number");
            return 0.0;
        }

        int javan_boolean_equals(void* left, void* right) {
            if (right == NULL) {
                return 0;
            }
            if (javan_registered_type_id(left) != JAVAN_TYPE_JAVA_LANG_BOOLEAN) {
                javan_panic("not a Boolean");
            }
            if (javan_registered_type_id(right) != JAVAN_TYPE_JAVA_LANG_BOOLEAN) {
                return 0;
            }
            return ((javan_boxed_boolean*) left)->value == ((javan_boxed_boolean*) right)->value ? 1 : 0;
        }

        static void* javan_file_time_from_millis(long long millis) {
            javan_file_time* object = (javan_file_time*) javan_alloc(sizeof(javan_file_time));
            object->millis = millis;
            javan_register_object((void*) object, JAVAN_TYPE_JAVA_NIO_FILE_ATTRIBUTE_FILE_TIME);
            return object;
        }

        long long javan_file_time_to_millis(void* value) {
            if (javan_registered_type_id(value) != JAVAN_TYPE_JAVA_NIO_FILE_ATTRIBUTE_FILE_TIME) {
                javan_panic("not a FileTime");
            }
            return ((javan_file_time*) value)->millis;
        }

        static void* javan_duration_from_parts(long long seconds, int nanos, int exact_millis, long long millis) {
            javan_duration* object = (javan_duration*) javan_alloc(sizeof(javan_duration));
            object->seconds = seconds;
            object->nanos = nanos;
            object->exact_millis = exact_millis;
            object->millis = millis;
            javan_register_object((void*) object, JAVAN_TYPE_JAVA_TIME_DURATION);
            return object;
        }

        void* javan_duration_of_millis(long long millis) {
            long long seconds = millis / 1000LL;
            int remainder = (int) (millis % 1000LL);
            if (remainder < 0) {
                remainder += 1000;
                seconds -= 1;
            }
            return javan_duration_from_parts(seconds, remainder * 1000000, 1, millis);
        }

        void* javan_duration_of_seconds(long long seconds) {
            return javan_duration_from_parts(seconds, 0, 0, 0);
        }

        void* javan_caller_runs_policy_new(void) {
            unsigned char* value = (unsigned char*) javan_alloc(sizeof(unsigned char));
            value[0] = 0;
            return (void*) value;
        }

        long long javan_duration_to_millis(void* value) {
            if (javan_registered_type_id(value) != JAVAN_TYPE_JAVA_TIME_DURATION) {
                javan_panic("not a Duration");
            }
            javan_duration* duration = (javan_duration*) value;
            if (duration->exact_millis != 0) {
                return duration->millis;
            }
            if (duration->seconds > LLONG_MAX / 1000LL || duration->seconds < LLONG_MIN / 1000LL) {
                javan_panic("duration toMillis overflow");
            }
            return (duration->seconds * 1000LL) + ((long long) duration->nanos / 1000000LL);
        }

        static unsigned long javan_count_threads(int started, int completed, int require_target, int exclude_current) {
            javan_runtime_lock_enter();
            unsigned long count = 0;
            javan_allocation_node* node = javan_allocations;
            while (node != NULL) {
                if (node->kind == JAVAN_HEAP_KIND_OBJECT && node->type_id == JAVAN_TYPE_JAVA_LANG_THREAD) {
                    javan_thread* thread = (javan_thread*) node->value;
                    if ((started < 0 || thread->started == started)
                        && (completed < 0 || thread->completed == completed)
                        && (require_target < 0 || (thread->target != NULL) == require_target)
                        && (exclude_current == 0 || node->value != javan_current_thread_value)) {
                        count++;
                    }
                }
                node = node->next;
            }
            javan_runtime_lock_leave();
            return count;
        }

        static int javan_thread_root_index(void* value) {
            for (int index = 0; index < javan_thread_root_count_value; index++) {
                if (javan_thread_roots_value[index] == value) {
                    return index;
                }
            }
            return -1;
        }

        static void javan_thread_root_ensure_capacity(int next_count) {
            if (next_count <= javan_thread_root_capacity_value) {
                return;
            }
            int next_capacity = javan_thread_root_capacity_value <= 0 ? 4 : javan_thread_root_capacity_value * 2;
            while (next_capacity < next_count) {
                next_capacity *= 2;
            }
            void** next_roots = (void**) javan_raw_calloc_retry(
                (unsigned long) next_capacity * sizeof(void*)
            );
            if (next_roots == NULL) {
                javan_panic("out of memory");
            }
            javan_root_frame*** next_frame_heads = (javan_root_frame***) javan_raw_calloc_retry(
                (unsigned long) next_capacity * sizeof(javan_root_frame**)
            );
            if (next_frame_heads == NULL) {
                free(next_roots);
                javan_panic("out of memory");
            }
            if (javan_thread_root_count_value > 0) {
                memcpy(
                    next_roots,
                    javan_thread_roots_value,
                    (unsigned long) javan_thread_root_count_value * sizeof(void*)
                );
                memcpy(
                    next_frame_heads,
                    javan_thread_root_frame_heads_value,
                    (unsigned long) javan_thread_root_count_value * sizeof(javan_root_frame**)
                );
            }
            free(javan_thread_roots_value);
            javan_thread_roots_value = next_roots;
            free(javan_thread_root_frame_heads_value);
            javan_thread_root_frame_heads_value = next_frame_heads;
            javan_thread_root_capacity_value = next_capacity;
            javan_heap_maybe_validate();
        }

        static void javan_thread_root_register(void* value) {
            javan_runtime_lock_enter();
            if (value == NULL) {
                javan_runtime_lock_leave();
                javan_panic("invalid thread root");
            }
            if (javan_thread_root_index(value) >= 0) {
                javan_runtime_lock_leave();
                javan_panic("thread root already registered");
            }
            javan_allocator_ensure_cleanup();
            void** javan_thread_root_register_roots[] = { &value };
            javan_root_frame_push(javan_thread_root_register_roots, 1);
            javan_thread_root_ensure_capacity(javan_thread_root_count_value + 1);
            javan_thread_roots_value[javan_thread_root_count_value] = value;
            javan_thread_root_frame_heads_value[javan_thread_root_count_value] = NULL;
            javan_thread_root_count_value++;
            javan_root_frame_pop(javan_thread_root_register_roots);
            javan_heap_maybe_validate();
            javan_runtime_lock_leave();
        }

        static void javan_thread_root_bind_current_frames(void* value) {
            javan_runtime_lock_enter();
            int index = javan_thread_root_index(value);
            if (index < 0) {
                javan_runtime_lock_leave();
                javan_panic("thread root not registered");
            }
            javan_thread_root_frame_heads_value[index] = &javan_root_frames_value;
            javan_heap_maybe_validate();
            javan_runtime_lock_leave();
        }

        static void javan_thread_root_unregister(void* value) {
            javan_runtime_lock_enter();
            int index = javan_thread_root_index(value);
            if (index < 0) {
                javan_runtime_lock_leave();
                javan_panic("thread root not registered");
            }
            javan_thread_root_count_value--;
            for (int next = index; next < javan_thread_root_count_value; next++) {
                javan_thread_roots_value[next] = javan_thread_roots_value[next + 1];
                javan_thread_root_frame_heads_value[next] = javan_thread_root_frame_heads_value[next + 1];
            }
            if (javan_thread_root_capacity_value > 0) {
                javan_thread_roots_value[javan_thread_root_count_value] = NULL;
                javan_thread_root_frame_heads_value[javan_thread_root_count_value] = NULL;
            }
            javan_heap_maybe_validate();
            javan_runtime_lock_leave();
        }

        unsigned long javan_heap_registered_thread_roots(void) {
            javan_runtime_lock_enter();
            unsigned long result = (unsigned long) javan_thread_root_count_value;
            javan_runtime_lock_leave();
            return result;
        }

        unsigned long javan_heap_thread_objects(void) {
            return javan_count_threads(-1, -1, -1, 0);
        }

        unsigned long javan_heap_started_threads(void) {
            return javan_count_threads(1, -1, -1, 0);
        }

        unsigned long javan_heap_completed_threads(void) {
            return javan_count_threads(-1, 1, -1, 0);
        }

        unsigned long javan_heap_active_threads(void) {
            return javan_count_threads(1, 0, -1, 1);
        }

        unsigned long javan_heap_threads_with_target(void) {
            return javan_count_threads(-1, -1, 1, 0);
        }

        int javan_heap_current_thread_root_present(void) {
            javan_runtime_lock_enter();
            int result = javan_current_thread_value != NULL
                && javan_find_allocation_locked(javan_current_thread_value, NULL) != NULL
                && javan_thread_root_index(javan_current_thread_value) >= 0;
            javan_runtime_lock_leave();
            return result;
        }

        static javan_thread* javan_require_thread(void* value) {
            if (javan_registered_type_id(value) != JAVAN_TYPE_JAVA_LANG_THREAD) {
                javan_panic("not a Thread");
            }
            return (javan_thread*) value;
        }

        static void javan_thread_mark_started(javan_thread* thread) {
            if (thread == NULL) {
                javan_panic("invalid Thread state");
            }
            thread->started = 1;
            thread->completed = 0;
            thread->future_cancelled = 0;
        }

        static void javan_thread_mark_completed(javan_thread* thread) {
            if (thread == NULL) {
                javan_panic("invalid Thread state");
            }
            thread->completed = 1;
            thread->park_permit = 0;
            thread->target = NULL;
            thread->scheduled_first_run_started = 0;
            thread->native_task = 0;
            thread->scheduled_executor = NULL;
            thread->thread_locals = NULL;
            javan_profile_thread_completion_count_value++;
        }

        static int javan_thread_has_live_lifecycle(javan_thread* thread) {
            if (thread == NULL) {
                javan_panic("invalid Thread state");
            }
            return thread->started != 0 && thread->completed == 0;
        }

        static void javan_thread_completion_reset(javan_thread* thread) {
            if (thread == NULL) {
                javan_panic("invalid Thread state");
            }
            #if defined(_WIN32)
            AcquireSRWLockExclusive(&thread->native_completion_lock);
            thread->native_completion_signaled = 0;
            ReleaseSRWLockExclusive(&thread->native_completion_lock);
            #else
            if (thread->native_sync_initialized == 0) {
                javan_panic("invalid Thread completion state");
            }
            if (pthread_mutex_lock(&thread->native_completion_mutex) != 0) {
                javan_panic("unable to acquire thread completion mutex");
            }
            thread->native_completion_signaled = 0;
            if (pthread_mutex_unlock(&thread->native_completion_mutex) != 0) {
                javan_panic("unable to release thread completion mutex");
            }
            #endif
        }

        static void javan_thread_completion_signal(javan_thread* thread) {
            if (thread == NULL) {
                javan_panic("invalid Thread state");
            }
            #if defined(_WIN32)
            AcquireSRWLockExclusive(&thread->native_completion_lock);
            thread->native_completion_signaled = 1;
            WakeAllConditionVariable(&thread->native_completion_cond);
            ReleaseSRWLockExclusive(&thread->native_completion_lock);
            #else
            if (thread->native_sync_initialized == 0) {
                javan_panic("invalid Thread completion state");
            }
            if (pthread_mutex_lock(&thread->native_completion_mutex) != 0) {
                javan_panic("unable to acquire thread completion mutex");
            }
            thread->native_completion_signaled = 1;
            if (pthread_cond_broadcast(&thread->native_completion_cond) != 0) {
                pthread_mutex_unlock(&thread->native_completion_mutex);
                javan_panic("unable to signal thread completion");
            }
            if (pthread_mutex_unlock(&thread->native_completion_mutex) != 0) {
                javan_panic("unable to release thread completion mutex");
            }
            #endif
        }

        static int javan_thread_completion_is_signaled(javan_thread* thread) {
            if (thread == NULL) {
                javan_panic("invalid Thread state");
            }
            #if defined(_WIN32)
            AcquireSRWLockShared(&thread->native_completion_lock);
            int signaled = thread->native_completion_signaled != 0;
            ReleaseSRWLockShared(&thread->native_completion_lock);
            return signaled;
            #else
            if (thread->native_sync_initialized == 0) {
                javan_panic("invalid Thread completion state");
            }
            if (pthread_mutex_lock(&thread->native_completion_mutex) != 0) {
                javan_panic("unable to acquire thread completion mutex");
            }
            int signaled = thread->native_completion_signaled != 0;
            if (pthread_mutex_unlock(&thread->native_completion_mutex) != 0) {
                javan_panic("unable to release thread completion mutex");
            }
            return signaled;
            #endif
        }

        static int javan_thread_current_interrupted_peek(void) {
            javan_runtime_lock_enter();
            javan_thread* thread = javan_current_thread_object();
            int interrupted = thread->interrupted;
            javan_runtime_lock_leave();
            return interrupted;
        }

        static void javan_thread_enter_live_root(void* value) {
            javan_thread* thread = javan_require_thread(value);
            javan_thread_completion_reset(thread);
            javan_runtime_lock_enter();
            javan_thread_mark_started(thread);
            javan_runtime_lock_leave();
            javan_thread_root_register(value);
        }

        static void javan_thread_rollback_live_root(void* value) {
            javan_thread* thread = javan_require_thread(value);
            javan_runtime_lock_enter();
            thread->started = 0;
            thread->completed = 0;
            thread->future_cancelled = 0;
            javan_runtime_lock_leave();
            javan_thread_root_unregister(value);
        }

        static void javan_thread_leave_live_root(void* value) {
            javan_runtime_lock_enter();
            javan_thread_mark_completed(javan_require_thread(value));
            javan_runtime_lock_leave();
            javan_thread_root_unregister(value);
        }

        static javan_thread* javan_thread_bootstrap_current(void) {
            javan_runtime_lock_enter();
            void* value = NULL;
            javan_thread_new_into(&value);
            javan_current_thread_value = value;
            javan_thread_mark_started((javan_thread*) value);
            javan_thread_root_register(value);
            javan_thread_root_bind_current_frames(value);
            javan_thread_assign_name_text((javan_thread*) value, "main");
            javan_runtime_lock_leave();
            return (javan_thread*) value;
        }

        static javan_thread* javan_current_thread_object(void) {
            if (javan_current_thread_value == NULL) {
                return javan_thread_bootstrap_current();
            }
            return (javan_thread*) javan_current_thread_value;
        }

        static void javan_pending_clear_state(javan_throwable_state* state) {
            state->pending_throwable_type = NULL;
            state->pending_throwable_object = NULL;
            state->pending_throwable_message = NULL;
            state->pending_throwable_cause = NULL;
            state->pending_throwable_class = NULL;
            state->pending_throwable_method = NULL;
            state->pending_throwable_file = NULL;
            state->pending_throwable_line = -1;
            state->pending_throwable_bytecode_offset = -1;
            state->pending_throwable_source_line = NULL;
        }

        static javan_throwable_state* javan_thread_throwable_state(javan_thread* thread) {
            if (thread == NULL) {
                javan_panic("missing throwable state thread");
            }
            if (thread->throwable_state != NULL) {
                return thread->throwable_state;
            }
            void* rooted_allocated = NULL;
            void** roots[] = { &rooted_allocated };
            javan_root_frame_push(roots, 1);
            javan_runtime_lock_enter();
            javan_alloc_runtime_rooted(
                sizeof(javan_throwable_state),
                &rooted_allocated,
                JAVAN_RUNTIME_KIND_THROWABLE_STATE
            );
            javan_throwable_state* allocated = (javan_throwable_state*) rooted_allocated;
            javan_pending_clear_state(allocated);
            if (thread->throwable_state == NULL) {
                thread->throwable_state = allocated;
            }
            javan_throwable_state* result = thread->throwable_state;
            javan_runtime_lock_leave();
            javan_root_frame_pop(roots);
            return result;
        }

        void javan_pending_throw(
            const char* throwable_type,
            void* message,
            const char* class_name,
            const char* method,
            const char* file,
            int line,
            int bytecode_offset,
            const char* source_line
        ) {
            if (throwable_type == NULL || throwable_type[0] == '\\0') {
                javan_panic("invalid pending throwable type");
            }
            javan_thread* thread = javan_current_thread_object();
            javan_throwable_state* state = javan_thread_throwable_state(thread);
            javan_runtime_lock_enter();
            state->pending_throwable_type = throwable_type;
            state->pending_throwable_object = NULL;
            state->pending_throwable_message = message;
            state->pending_throwable_cause = NULL;
            state->pending_throwable_class = class_name;
            state->pending_throwable_method = method;
            state->pending_throwable_file = file;
            state->pending_throwable_line = line;
            state->pending_throwable_bytecode_offset = bytecode_offset;
            state->pending_throwable_source_line = source_line;
            javan_runtime_lock_leave();
        }

        void javan_pending_throw_with_cause(
            const char* throwable_type,
            void* message,
            void* cause
        ) {
            javan_pending_throw(throwable_type, message, NULL, NULL, NULL, -1, -1, NULL);
            javan_thread* thread = javan_current_thread_object();
            javan_runtime_lock_enter();
            thread->throwable_state->pending_throwable_cause = cause;
            javan_runtime_lock_leave();
        }

        """;

    private static final String SOURCE_HEAP_ALLOC_EXCEPTIONS = """
        static javan_caught_throwable* javan_generated_throwable_state(void* value) {
            return (javan_caught_throwable*) javan_generated_object_runtime_state(
                value,
                JAVAN_RUNTIME_KIND_CAUGHT_THROWABLE
            );
        }

        void javan_generated_throwable_initialize(void* value, void* message) {
            if (value == NULL) {
                javan_panic("invalid generated throwable");
            }
            int type_id = javan_registered_type_id(value);
            JavanTypeDescriptor* descriptor = javan_type_descriptor_for(type_id);
            if (descriptor == NULL || descriptor->jvm_name == NULL || descriptor->jvm_name[0] == '\\0') {
                javan_panic("invalid generated throwable type");
            }
            void* rooted_value = value;
            void* rooted_message = message;
            void* rooted_state = NULL;
            void** roots[] = { &rooted_value, &rooted_message, &rooted_state };
            javan_root_frame_push(roots, 3);
            javan_runtime_lock_enter();
            javan_alloc_runtime_rooted(
                sizeof(javan_caught_throwable),
                &rooted_state,
                JAVAN_RUNTIME_KIND_CAUGHT_THROWABLE
            );
            javan_caught_throwable* state = (javan_caught_throwable*) rooted_state;
            state->throwable_type = descriptor->jvm_name;
            state->throwable_message = rooted_message;
            state->throwable_cause = NULL;
            state->throwable_class = NULL;
            state->throwable_method = NULL;
            state->throwable_file = NULL;
            state->throwable_line = -1;
            state->throwable_bytecode_offset = -1;
            state->throwable_source_line = NULL;
            javan_generated_object_attach_runtime_state(
                rooted_value,
                rooted_state,
                JAVAN_RUNTIME_KIND_CAUGHT_THROWABLE
            );
            javan_runtime_lock_leave();
            javan_root_frame_pop(roots);
        }

        void javan_pending_throw_object(
            void* value,
            const char* class_name,
            const char* method,
            const char* file,
            int line,
            int bytecode_offset,
            const char* source_line
        ) {
            if (value == NULL) {
                javan_pending_throw(
                    "java/lang/NullPointerException",
                    (void*) "Cannot throw null",
                    class_name,
                    method,
                    file,
                    line,
                    bytecode_offset,
                    source_line
                );
                return;
            }
            javan_caught_throwable* throwable = javan_generated_throwable_state(value);
            if (throwable == NULL || throwable->throwable_type == NULL) {
                javan_panic("invalid generated throwable state");
            }
            throwable->throwable_class = class_name;
            throwable->throwable_method = method;
            throwable->throwable_file = file;
            throwable->throwable_line = line;
            throwable->throwable_bytecode_offset = bytecode_offset;
            throwable->throwable_source_line = source_line;
            javan_pending_throw(throwable->throwable_type, throwable->throwable_message,
                class_name, method, file, line, bytecode_offset, source_line);
            javan_thread* thread = javan_current_thread_object();
            javan_runtime_lock_enter();
            thread->throwable_state->pending_throwable_object = value;
            thread->throwable_state->pending_throwable_cause = throwable->throwable_cause;
            javan_runtime_lock_leave();
        }

        int javan_pending_has(void) {
            if (javan_current_thread_value == NULL) {
                return 0;
            }
            javan_throwable_state* state = ((javan_thread*) javan_current_thread_value)->throwable_state;
            return state != NULL && state->pending_throwable_type != NULL;
        }

        int javan_pending_type_is(void* throwable_type) {
            if (throwable_type == NULL || javan_current_thread_value == NULL) {
                return 0;
            }
            javan_throwable_state* state = ((javan_thread*) javan_current_thread_value)->throwable_state;
            const char* actual = state == NULL ? NULL : state->pending_throwable_type;
            return actual != NULL && strcmp(actual, (const char*) throwable_type) == 0;
        }

        static const char* javan_throwable_parent(const char* throwable_type) {
            const char* platform_parent = javan_platform_throwable_parent(throwable_type);
            if (platform_parent[0] != '\\0' || strcmp(throwable_type, "java/lang/Throwable") == 0) {
                return platform_parent;
            }
            for (int index = 0; index < javan_type_descriptor_count_value; index++) {
                JavanTypeDescriptor* descriptor = &javan_type_descriptors_value[index];
                if (strcmp(descriptor->jvm_name, throwable_type) == 0) {
                    return descriptor->super_name;
                }
            }
            return "";
        }

        static int javan_known_throwable_type(const char* throwable_type) {
            const char* current = throwable_type;
            for (int depth = 0; current != NULL && current[0] != '\\0'
                && depth <= javan_type_descriptor_count_value + 64; depth++) {
                if (strcmp(current, "java/lang/Throwable") == 0) {
                    return 1;
                }
                current = javan_throwable_parent(current);
            }
            return 0;
        }

        int javan_pending_type_assignable_to(void* catch_type) {
            if (catch_type == NULL || javan_current_thread_value == NULL) {
                return 0;
            }
            const char* expected = (const char*) catch_type;
            if (javan_known_throwable_type(expected) == 0) {
                return 0;
            }
            javan_throwable_state* state = ((javan_thread*) javan_current_thread_value)->throwable_state;
            const char* current = state == NULL ? NULL : state->pending_throwable_type;
            while (current != NULL && current[0] != '\\0') {
                if (javan_known_throwable_type(current) == 0) {
                    return 0;
                }
                if (strcmp(current, expected) == 0) {
                    return 1;
                }
                current = javan_throwable_parent(current);
            }
            return 0;
        }

        static javan_caught_throwable* javan_require_caught_throwable(void* value) {
            if (value == NULL) {
                javan_panic("missing caught throwable");
            }
            javan_runtime_lock_enter();
            javan_allocation_node* node = javan_find_allocation_locked(value, NULL);
            if (node == NULL) {
                javan_runtime_lock_leave();
                javan_panic("invalid caught throwable");
            }
            if (node->kind == JAVAN_HEAP_KIND_OBJECT && node->type_id > 0) {
                struct javan_object_header* header = (struct javan_object_header*) value;
                if (header->_javan_runtime_kind != JAVAN_RUNTIME_KIND_CAUGHT_THROWABLE
                    || header->_javan_runtime_state == NULL) {
                    javan_runtime_lock_leave();
                    javan_panic("invalid caught throwable");
                }
                javan_caught_throwable* state = (javan_caught_throwable*) header->_javan_runtime_state;
                javan_runtime_lock_leave();
                return state;
            }
            if (node->kind != JAVAN_HEAP_KIND_RUNTIME
                || node->runtime_kind != JAVAN_RUNTIME_KIND_CAUGHT_THROWABLE) {
                javan_runtime_lock_leave();
                javan_panic("invalid caught throwable");
            }
            javan_runtime_lock_leave();
            return (javan_caught_throwable*) value;
        }

        void javan_pending_catch_into(void** result) {
            if (result == NULL) {
                javan_panic("missing pending catch result");
            }
            javan_thread* thread = javan_current_thread_object();
            javan_runtime_lock_enter();
            *result = NULL;
            javan_throwable_state* pending = thread->throwable_state;
            if (pending != NULL && pending->pending_throwable_object != NULL) {
                *result = pending->pending_throwable_object;
                javan_pending_clear_state(pending);
                javan_runtime_lock_leave();
                return;
            }
            javan_runtime_lock_leave();
            void* rooted_caught = NULL;
            void** roots[] = { &rooted_caught };
            javan_root_frame_push(roots, 1);
            javan_alloc_runtime_rooted(
                sizeof(javan_caught_throwable),
                &rooted_caught,
                JAVAN_RUNTIME_KIND_CAUGHT_THROWABLE
            );
            javan_caught_throwable* caught = (javan_caught_throwable*) rooted_caught;
            javan_runtime_lock_enter();
            javan_throwable_state* state = thread->throwable_state;
            if (state == NULL || state->pending_throwable_type == NULL) {
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                javan_panic("missing pending throwable");
            }
            caught->throwable_type = state->pending_throwable_type;
            caught->throwable_message = state->pending_throwable_message;
            caught->throwable_cause = state->pending_throwable_cause;
            caught->throwable_class = state->pending_throwable_class;
            caught->throwable_method = state->pending_throwable_method;
            caught->throwable_file = state->pending_throwable_file;
            caught->throwable_line = state->pending_throwable_line;
            caught->throwable_bytecode_offset = state->pending_throwable_bytecode_offset;
            caught->throwable_source_line = state->pending_throwable_source_line;
            javan_pending_clear_state(state);
            *result = rooted_caught;
            javan_runtime_lock_leave();
            javan_root_frame_pop(roots);
        }

        void* javan_caught_throwable_message(void* value) {
            return javan_require_caught_throwable(value)->throwable_message;
        }

        void* javan_caught_throwable_cause(void* value) {
            return javan_require_caught_throwable(value)->throwable_cause;
        }

        void javan_pending_wrap_initializer(void) {
            if (!javan_pending_has() || javan_pending_type_assignable_to((void*) "java/lang/Error")) {
                return;
            }
            void* cause = NULL;
            void** roots[] = { &cause };
            javan_root_frame_push(roots, 1);
            javan_pending_catch_into(&cause);
            javan_caught_throwable* caught = javan_require_caught_throwable(cause);
            javan_pending_throw("java/lang/ExceptionInInitializerError", NULL,
                caught->throwable_class, caught->throwable_method, caught->throwable_file,
                caught->throwable_line, caught->throwable_bytecode_offset, caught->throwable_source_line);
            javan_thread* thread = javan_current_thread_object();
            javan_runtime_lock_enter();
            thread->throwable_state->pending_throwable_cause = cause;
            javan_runtime_lock_leave();
            javan_root_frame_pop(roots);
        }

        void javan_pending_rethrow(void* value) {
            javan_caught_throwable* caught = javan_require_caught_throwable(value);
            javan_thread* thread = javan_current_thread_object();
            javan_throwable_state* state = javan_thread_throwable_state(thread);
            javan_runtime_lock_enter();
            state->pending_throwable_type = caught->throwable_type;
            state->pending_throwable_object = value;
            state->pending_throwable_message = caught->throwable_message;
            state->pending_throwable_cause = caught->throwable_cause;
            state->pending_throwable_class = caught->throwable_class;
            state->pending_throwable_method = caught->throwable_method;
            state->pending_throwable_file = caught->throwable_file;
            state->pending_throwable_line = caught->throwable_line;
            state->pending_throwable_bytecode_offset = caught->throwable_bytecode_offset;
            state->pending_throwable_source_line = caught->throwable_source_line;
            javan_runtime_lock_leave();
        }

        void javan_pending_clear(void) {
            javan_thread* thread = javan_current_thread_object();
            javan_runtime_lock_enter();
            javan_throwable_state* state = thread->throwable_state;
            if (state != NULL) {
                javan_pending_clear_state(state);
            }
            javan_runtime_lock_leave();
        }

        void javan_pending_panic(void) {
            javan_thread* thread = javan_current_thread_object();
            javan_runtime_lock_enter();
            javan_throwable_state* state = thread->throwable_state;
            if (state == NULL || state->pending_throwable_type == NULL) {
                javan_runtime_lock_leave();
                javan_panic("missing pending throwable");
            }
            const char* class_name = state->pending_throwable_class;
            const char* method = state->pending_throwable_method;
            const char* file = state->pending_throwable_file;
            const int line = state->pending_throwable_line;
            const int bytecode_offset = state->pending_throwable_bytecode_offset;
            const char* source_line = state->pending_throwable_source_line;
            const char* detail_source = state->pending_throwable_message == NULL
                ? "javan panic"
                : (const char*) state->pending_throwable_message;
            char summary_copy[256];
            snprintf(
                summary_copy,
                sizeof(summary_copy),
                "uncaught Java exception (%s)",
                state->pending_throwable_type
            );
            char detail_copy[256];
            javan_copy_error_field(detail_copy, sizeof(detail_copy), detail_source);
            javan_pending_clear_state(state);
            javan_runtime_lock_leave();
            javan_panic_at(
                "JAVAN-RUNTIME-PANIC",
                summary_copy,
                class_name,
                method,
                file,
                line,
                bytecode_offset,
                source_line,
                "An exception reached the native boundary without a supported catch block.",
                "Catch it in Java or let the application terminate intentionally.",
                detail_copy
            );
        }

        void* javan_thread_current(void) {
            return (void*) javan_current_thread_object();
        }

        void* javan_thread_get_name(void* value) {
            javan_thread* thread = javan_require_thread(value);
            if (thread->name == NULL) {
                return javan_thread_copy_default_virtual_name();
            }
            return thread->name;
        }

        void javan_thread_set_name(void* value, void* name) {
            javan_thread* thread = javan_require_thread(value);
            javan_objects_require_non_null_msg(name, "null Thread name");
            thread->name = (char*) name;
        }

        void javan_thread_set_name_nullable(void* value, void* name) {
            if (name == NULL) {
                return;
            }
            javan_thread_set_name(value, name);
        }

        void javan_thread_set_daemon(void* value, int daemon) {
            javan_require_thread(value)->daemon = daemon != 0 ? 1 : 0;
        }

        int javan_thread_is_daemon(void* value) {
            return javan_require_thread(value)->daemon != 0;
        }

        void javan_thread_set_priority(void* value, int priority) {
            if (priority < 1 || priority > 10) {
                javan_panic("invalid Thread priority");
            }
            javan_require_thread(value)->priority = priority;
        }

        int javan_thread_get_priority(void* value) {
            return javan_require_thread(value)->priority;
        }

        long long javan_thread_get_id(void* value) {
            return javan_require_thread(value)->id;
        }

        void javan_thread_detach_current(void) {
            if (javan_current_thread_value == NULL) {
                return;
            }
            if (javan_root_frame_depth_value != 0 || javan_frame_root_count_value != 0) {
                javan_panic("cannot detach current thread with live root frames");
            }
            if (javan_native_resource_frames_value != NULL) {
                javan_panic("cannot detach current thread with live native resources");
            }
            javan_root_frame_cache_cleanup();
            javan_thread_leave_live_root(javan_current_thread_value);
            javan_current_thread_value = NULL;
        }

        void javan_thread_set_target(void* value, void* target) {
            javan_thread* thread = javan_require_thread(value);
            thread->target = target;
            thread->native_task = 0;
        }

        void javan_thread_set_native_http_server(void* value, void* server) {
            javan_thread* thread = javan_require_thread(value);
            if (server == NULL) {
                javan_panic("null HttpServer worker target");
            }
            thread->target = server;
            thread->native_task = 1;
        }

        static javan_thread_local* javan_require_thread_local(void* value) {
            if (value == NULL) {
                javan_panic("null ThreadLocal");
            }
            const int type_id = javan_registered_type_id(value);
            if (type_id != JAVAN_TYPE_JAVA_LANG_THREAD_LOCAL
                && type_id != JAVAN_TYPE_JAVA_LANG_INHERITABLE_THREAD_LOCAL) {
                javan_panic("unsupported ThreadLocal object");
            }
            return (javan_thread_local*) value;
        }

        static int javan_thread_local_is_inheritable(void* value) {
            return javan_require_thread_local(value)->inheritable != 0;
        }

        static javan_object_map* javan_thread_local_storage(javan_thread* thread) {
            if (thread->thread_locals != NULL) {
                return javan_map_checked(thread->thread_locals);
            }
            void* thread_root = (void*) thread;
            void* map_value = NULL;
            void** javan_thread_local_storage_roots[] = {
                (void**) &thread_root,
                (void**) &map_value
            };
            javan_root_frame_push(javan_thread_local_storage_roots, 2);
            javan_hashmap_new_into(&map_value);
            ((javan_thread*) thread_root)->thread_locals = map_value;
            javan_root_frame_pop(javan_thread_local_storage_roots);
            return javan_map_checked(map_value);
        }

        static int javan_map_find_identity(javan_object_map* map, void* key) {
            while (map->backing != NULL) map = map->backing;
            for (int index = 0; index < map->length; index++) {
                if (map->keys[index] == key) {
                    return index;
                }
            }
            return -1;
        }

        static void javan_thread_local_inherit_storage(javan_thread* parent, javan_thread* child) {
            if (parent == NULL || child == NULL || parent->thread_locals == NULL) {
                return;
            }
            javan_object_map* parent_storage = javan_map_checked(parent->thread_locals);
            int inheritable_entries = 0;
            for (int index = 0; index < parent_storage->length; index++) {
                if (javan_thread_local_is_inheritable(parent_storage->keys[index])) {
                    inheritable_entries++;
                }
            }
            if (inheritable_entries == 0) {
                return;
            }
            javan_object_map* child_storage = javan_thread_local_storage(child);
            for (int index = 0; index < parent_storage->length; index++) {
                if (!javan_thread_local_is_inheritable(parent_storage->keys[index])) {
                    continue;
                }
                void* key_root = parent_storage->keys[index];
                void* value_root = parent_storage->values[index];
                void** javan_thread_local_inherit_roots[] = {
                    (void**) &child_storage,
                    (void**) &key_root,
                    (void**) &value_root
                };
                javan_root_frame_push(javan_thread_local_inherit_roots, 3);
                javan_map_ensure_capacity(child_storage, child_storage->length + 1);
                child_storage->keys[child_storage->length] = key_root;
                child_storage->values[child_storage->length] = value_root;
                child_storage->length++;
                child_storage->mod_count++;
                javan_root_frame_pop(javan_thread_local_inherit_roots);
            }
        }

        void* javan_thread_local_get(void* value) {
            javan_require_thread_local(value);
            javan_thread* thread = javan_current_thread_object();
            javan_runtime_lock_enter();
            javan_profile_thread_local_get_calls_value++;
            if (thread->thread_locals == NULL) {
                javan_runtime_lock_leave();
                return NULL;
            }
            javan_object_map* storage = javan_map_checked(thread->thread_locals);
            int index = javan_map_find_identity(storage, value);
            void* result = index < 0 ? NULL : storage->values[index];
            javan_runtime_lock_leave();
            return result;
        }

        void javan_thread_local_set(void* value, void* thread_local_value) {
            javan_require_thread_local(value);
            javan_thread* thread = javan_current_thread_object();
            javan_runtime_lock_enter();
            javan_profile_thread_local_set_calls_value++;
            javan_object_map* storage = javan_thread_local_storage(thread);
            int index = javan_map_find_identity(storage, value);
            if (index >= 0) {
                storage->values[index] = thread_local_value;
                javan_runtime_lock_leave();
                return;
            }
            void* key_root = value;
            void* element_root = thread_local_value;
            void** javan_thread_local_set_roots[] = {
                (void**) &storage,
                (void**) &key_root,
                (void**) &element_root
            };
            javan_root_frame_push(javan_thread_local_set_roots, 3);
            javan_map_ensure_capacity(storage, storage->length + 1);
            storage->keys[storage->length] = key_root;
            storage->values[storage->length] = element_root;
            storage->length++;
            storage->mod_count++;
            javan_root_frame_pop(javan_thread_local_set_roots);
            javan_runtime_lock_leave();
        }

        void javan_thread_local_remove(void* value) {
            javan_require_thread_local(value);
            javan_thread* thread = javan_current_thread_object();
            javan_runtime_lock_enter();
            javan_profile_thread_local_remove_calls_value++;
            if (thread->thread_locals == NULL) {
                javan_runtime_lock_leave();
                return;
            }
            javan_object_map* storage = javan_map_checked(thread->thread_locals);
            int index = javan_map_find_identity(storage, value);
            if (index < 0) {
                javan_runtime_lock_leave();
                return;
            }
            for (int cursor = index + 1; cursor < storage->length; cursor++) {
                storage->keys[cursor - 1] = storage->keys[cursor];
                storage->values[cursor - 1] = storage->values[cursor];
            }
            storage->length--;
            storage->keys[storage->length] = NULL;
            storage->values[storage->length] = NULL;
            storage->mod_count++;
            javan_runtime_lock_leave();
        }

        static long long javan_time_unit_to_nanos(void* unit, long long value) {
            const char* name = (const char*) unit;
            if (name == NULL) {
                javan_panic("unsupported TimeUnit");
            }
            if (value < 0LL) {
                javan_panic("negative schedule duration");
            }
            if (javan_string_equals(name, "NANOSECONDS")) {
                return value;
            }
            if (javan_string_equals(name, "MICROSECONDS")) {
                return value * 1000LL;
            }
            if (javan_string_equals(name, "MILLISECONDS")) {
                return value * 1000000LL;
            }
            if (javan_string_equals(name, "SECONDS")) {
                return value * 1000000000LL;
            }
            if (javan_string_equals(name, "MINUTES")) {
                return value * 60LL * 1000000000LL;
            }
            if (javan_string_equals(name, "HOURS")) {
                return value * 3600LL * 1000000000LL;
            }
            if (javan_string_equals(name, "DAYS")) {
                return value * 86400LL * 1000000000LL;
            }
            javan_panic("unsupported TimeUnit");
            return 0LL;
        }

        static int javan_thread_scheduler_closed(javan_thread* thread) {
            if (thread == NULL
                || (thread->schedule_mode != 2 && thread->schedule_mode != 3)
                || thread->scheduled_executor == NULL) {
                return 0;
            }
            return javan_scheduled_thread_pool_executor_checked(thread->scheduled_executor)->closed != 0;
        }

        static int javan_thread_sleep_nanos_interruptible(javan_thread* thread, long long nanos) {
            if (nanos <= 0LL) {
                return 0;
            }
            long long started = javan_system_nano_time();
            while (1) {
                if (javan_thread_current_interrupted_peek() != 0) {
                    (void) javan_thread_interrupted();
                    return 1;
                }
                if (thread != NULL && thread->future_cancelled != 0) {
                    return 2;
                }
                if (javan_thread_scheduler_closed(thread) != 0) {
                    return 2;
                }
                long long elapsed = javan_system_nano_time() - started;
                if (elapsed >= nanos) {
                    return 0;
                }
                long long remaining = nanos - elapsed;
                long long chunk_nanos = remaining > 5000000LL ? 5000000LL : remaining;
                if (chunk_nanos <= 0LL) {
                    return 0;
                }
                javan_sleep_micros((unsigned long) ((chunk_nanos + 999LL) / 1000LL));
            }
        }

        static void javan_thread_run_registered_target(void* value) {
            javan_thread* thread = javan_require_thread(value);
            void* target = thread->target;
            void** javan_thread_start_roots[] = { &value, &target };
            javan_root_frame_push(javan_thread_start_roots, 2);
            if (thread->native_task == 1) {
                javan_http_server_run(target);
            } else if (thread->schedule_mode == 0) {
                if (thread->future_cancelled == 0 && target != NULL) {
                    javan_thread_run_target(target);
                }
            } else {
                long long next_fire = javan_system_nano_time() + thread->scheduled_initial_delay_nanos;
                if (thread->scheduled_initial_delay_nanos > 0LL
                    && javan_thread_sleep_nanos_interruptible(thread, thread->scheduled_initial_delay_nanos) != 0) {
                    if (javan_root_frames_value != NULL && javan_root_frames_value->roots == javan_thread_start_roots) {
                        javan_root_frame_pop(javan_thread_start_roots);
                    }
                    return;
                }
                while (1) {
                    if (thread->future_cancelled != 0) {
                        break;
                    }
                    if (javan_thread_scheduler_closed(thread) != 0) {
                        break;
                    }
                    if (target != NULL) {
                        thread->scheduled_first_run_started = 1;
                        javan_thread_run_target(target);
                    }
                    if ((thread->schedule_mode != 2 && thread->schedule_mode != 3) || thread->scheduled_period_nanos <= 0LL) {
                        break;
                    }
                    if (javan_thread_current_interrupted_peek() != 0) {
                        (void) javan_thread_interrupted();
                        break;
                    }
                    long long remaining;
                    if (thread->schedule_mode == 2) {
                        next_fire += thread->scheduled_period_nanos;
                        remaining = next_fire - javan_system_nano_time();
                    } else {
                        remaining = thread->scheduled_period_nanos;
                    }
                    if (remaining > 0LL && javan_thread_sleep_nanos_interruptible(thread, remaining) != 0) {
                        break;
                    }
                }
            }
            if (javan_root_frames_value != NULL && javan_root_frames_value->roots == javan_thread_start_roots) {
                javan_root_frame_pop(javan_thread_start_roots);
            }
        }

        #if defined(_WIN32)
        static unsigned __stdcall javan_thread_host_start(void* argument) {
        #else
        static void* javan_thread_host_start(void* argument) {
        #endif
            void* value = argument;
            javan_thread* thread = javan_require_thread(value);
            javan_current_thread_value = value;
            javan_thread_root_bind_current_frames(value);
            javan_thread_run_registered_target(value);
            javan_root_frame_cache_cleanup();
            javan_runtime_lock_enter();
            javan_thread_leave_live_root(value);
            #if defined(_WIN32)
            if (thread->native_handle != NULL) {
                CloseHandle((HANDLE) thread->native_handle);
                thread->native_handle = NULL;
            }
            #endif
            javan_thread_completion_signal(thread);
            javan_current_thread_value = NULL;
            javan_runtime_lock_leave();
            #if defined(_WIN32)
            return 0U;
            #else
            return NULL;
            #endif
        }

        static void javan_thread_wait_for_completion(javan_thread* thread) {
            javan_runtime_lock_enter();
            int started = thread->started != 0;
            javan_runtime_lock_leave();
            if (started == 0) {
                return;
            }
            #if defined(_WIN32)
            AcquireSRWLockExclusive(&thread->native_completion_lock);
            while (thread->native_completion_signaled == 0) {
                if (SleepConditionVariableSRW(
                    &thread->native_completion_cond,
                    &thread->native_completion_lock,
                    INFINITE,
                    0
                ) == 0) {
                    ReleaseSRWLockExclusive(&thread->native_completion_lock);
                    javan_panic("Thread.join host wait failed");
                }
            }
            ReleaseSRWLockExclusive(&thread->native_completion_lock);
            #else
            if (thread->native_sync_initialized == 0) {
                javan_panic("invalid Thread completion state");
            }
            if (pthread_mutex_lock(&thread->native_completion_mutex) != 0) {
                javan_panic("unable to acquire thread completion mutex");
            }
            while (thread->native_completion_signaled == 0) {
                if (pthread_cond_wait(&thread->native_completion_cond, &thread->native_completion_mutex) != 0) {
                    pthread_mutex_unlock(&thread->native_completion_mutex);
                    javan_panic("Thread.join host wait failed");
                }
            }
            if (pthread_mutex_unlock(&thread->native_completion_mutex) != 0) {
                javan_panic("unable to release thread completion mutex");
            }
            #endif
        }

        #if defined(__GNUC__) || defined(__clang__)
        __attribute__((weak))
        #endif
        void javan_thread_run_target(void* target) {
            (void) target;
            javan_panic("Thread.start with Runnable target has no closed-world Runnable.run implementation");
        }

        #if defined(__GNUC__) || defined(__clang__)
        __attribute__((weak))
        #endif
        void javan_http_server_handle(void* handler, void* exchange) {
            (void) handler;
            (void) exchange;
            javan_panic("HttpServer.start has no closed-world HttpHandler.handle implementation");
        }

        void javan_thread_sleep_millis(long long millis) {
            if (millis < 0) {
                javan_panic("negative Thread.sleep millis");
            }
            while (millis > 0) {
                long long chunk = millis > 60000LL ? 60000LL : millis;
                javan_sleep_micros((unsigned long) (chunk * 1000LL));
                millis -= chunk;
            }
        }

        int javan_thread_sleep_millis_interruptible(long long millis) {
            if (millis < 0) {
                javan_panic("negative Thread.sleep millis");
            }
            while (millis > 0) {
                if (javan_thread_current_interrupted_peek() != 0) {
                    (void) javan_thread_interrupted();
                    return 1;
                }
                long long chunk = millis > 5LL ? 5LL : millis;
                javan_sleep_micros((unsigned long) (chunk * 1000LL));
                millis -= chunk;
            }
            if (javan_thread_current_interrupted_peek() != 0) {
                (void) javan_thread_interrupted();
                return 1;
            }
            return 0;
        }

        int javan_thread_sleep_millis_nanos_interruptible(long long millis, int nanos) {
            if (millis < 0) {
                javan_panic("negative Thread.sleep millis");
            }
            if (nanos < 0 || nanos > 999999) {
                javan_panic("invalid Thread.sleep nanos");
            }
            long long total_nanos = (millis * 1000000LL) + (long long) nanos;
            if (total_nanos <= 0LL) {
                return 0;
            }
            return javan_thread_sleep_nanos_interruptible(javan_current_thread_object(), total_nanos);
        }

        void javan_thread_yield(void) {
            javan_os_thread_yield();
        }

        void javan_thread_on_spin_wait(void) {
            javan_cpu_spin_wait_hint();
        }

        int javan_thread_interrupted(void) {
            javan_runtime_lock_enter();
            javan_thread* thread = javan_current_thread_object();
            int interrupted = thread->interrupted;
            thread->interrupted = 0;
            javan_runtime_lock_leave();
            return interrupted;
        }

        void javan_thread_interrupt(void* value) {
            javan_runtime_lock_enter();
            javan_profile_thread_interrupt_calls_value++;
            javan_require_thread(value)->interrupted = 1;
            javan_runtime_lock_leave();
        }

        int javan_future_cancel(void* value, int may_interrupt_if_running) {
            javan_thread* thread = javan_require_thread(value);
            javan_runtime_lock_enter();
            int already_done = thread->completed != 0 || thread->future_cancelled != 0;
            if (already_done != 0) {
                javan_runtime_lock_leave();
                return 0;
            }
            thread->future_cancelled = 1;
            if (may_interrupt_if_running != 0) {
                thread->interrupted = 1;
                javan_profile_thread_interrupt_calls_value++;
            }
            javan_runtime_lock_leave();
            return 1;
        }

        int javan_future_is_done(void* value) {
            javan_thread* thread = javan_require_thread(value);
            javan_runtime_lock_enter();
            int done = thread->completed != 0 || thread->future_cancelled != 0;
            javan_runtime_lock_leave();
            return done;
        }

        int javan_future_is_cancelled(void* value) {
            javan_thread* thread = javan_require_thread(value);
            javan_runtime_lock_enter();
            int cancelled = thread->future_cancelled != 0;
            javan_runtime_lock_leave();
            return cancelled;
        }

        void javan_thread_park(void) {
            javan_runtime_lock_enter();
            javan_profile_thread_park_calls_value++;
            javan_runtime_lock_leave();
            while (1) {
                javan_runtime_lock_enter();
                javan_thread* thread = javan_current_thread_object();
                if (thread->interrupted != 0) {
                    javan_runtime_lock_leave();
                    return;
                }
                if (thread->park_permit != 0) {
                    thread->park_permit = 0;
                    javan_runtime_lock_leave();
                    return;
                }
                javan_runtime_lock_leave();
                javan_sleep_micros(5000UL);
            }
        }

        void javan_thread_park_nanos(long long nanos) {
            if (nanos <= 0LL) {
                return;
            }
            javan_runtime_lock_enter();
            javan_profile_thread_park_nanos_calls_value++;
            javan_runtime_lock_leave();
            long long started = javan_system_nano_time();
            while (1) {
                javan_runtime_lock_enter();
                javan_thread* thread = javan_current_thread_object();
                if (thread->interrupted != 0) {
                    javan_runtime_lock_leave();
                    return;
                }
                if (thread->park_permit != 0) {
                    thread->park_permit = 0;
                    javan_runtime_lock_leave();
                    return;
                }
                javan_runtime_lock_leave();
                long long elapsed = javan_system_nano_time() - started;
                if (elapsed >= nanos) {
                    return;
                }
                long long remaining = nanos - elapsed;
                long long chunk_nanos = remaining > 5000000LL ? 5000000LL : remaining;
                if (chunk_nanos <= 0LL) {
                    return;
                }
                javan_sleep_micros((unsigned long) ((chunk_nanos + 999LL) / 1000LL));
            }
        }

        void javan_thread_park_until(long long deadline_millis) {
            javan_runtime_lock_enter();
            javan_profile_thread_park_until_calls_value++;
            javan_runtime_lock_leave();
            while (1) {
                javan_runtime_lock_enter();
                javan_thread* thread = javan_current_thread_object();
                if (thread->interrupted != 0) {
                    javan_runtime_lock_leave();
                    return;
                }
                if (thread->park_permit != 0) {
                    thread->park_permit = 0;
                    javan_runtime_lock_leave();
                    return;
                }
                javan_runtime_lock_leave();
                long long now = javan_system_current_time_millis();
                if (now >= deadline_millis) {
                    return;
                }
                long long remaining_millis = deadline_millis - now;
                long long chunk_millis = remaining_millis > 5LL ? 5LL : remaining_millis;
                if (chunk_millis <= 0LL) {
                    return;
                }
                javan_sleep_micros((unsigned long) (chunk_millis * 1000LL));
            }
        }

        void javan_thread_unpark(void* value) {
            if (value == NULL) {
                return;
            }
            javan_runtime_lock_enter();
            javan_profile_thread_unpark_calls_value++;
            javan_require_thread(value)->park_permit = 1;
            javan_runtime_lock_leave();
        }

        int javan_thread_is_interrupted(void* value) {
            javan_runtime_lock_enter();
            int interrupted = javan_require_thread(value)->interrupted;
            javan_runtime_lock_leave();
            return interrupted;
        }

        int javan_thread_is_alive(void* value) {
            javan_runtime_lock_enter();
            javan_thread* thread = javan_require_thread(value);
            if (thread == javan_current_thread_object()) {
                javan_runtime_lock_leave();
                return 1;
            }
            int alive = javan_thread_has_live_lifecycle(thread);
            javan_runtime_lock_leave();
            return alive;
        }

        int javan_thread_is_virtual(void* value) {
            javan_runtime_lock_enter();
            int virtual_thread = javan_require_thread(value)->virtual_thread;
            javan_runtime_lock_leave();
            return virtual_thread;
        }

        void javan_thread_start(void* value) {
            javan_thread* thread = javan_require_thread(value);
            if (thread == javan_current_thread_object() || thread->started != 0) {
                javan_panic("Thread.start duplicate is not supported yet");
            }
            javan_thread* parent = javan_current_thread_object();
            javan_thread_enter_live_root(value);
            javan_runtime_lock_enter();
            javan_profile_thread_start_calls_value++;
            if (thread->inherit_inheritable_thread_locals != 0) {
                javan_thread_local_inherit_storage(parent, thread);
            }
            javan_runtime_lock_leave();
            #if defined(_WIN32)
            thread->native_handle = (void*) _beginthreadex(NULL, 0, javan_thread_host_start, value, 0, NULL);
            if (thread->native_handle == NULL) {
                javan_thread_rollback_live_root(value);
                javan_panic("Thread.start host create failed");
            }
            #else
            pthread_attr_t attributes;
            if (pthread_attr_init(&attributes) != 0) {
                javan_thread_rollback_live_root(value);
                javan_panic("Thread.start host create failed");
            }
            if (pthread_attr_setdetachstate(&attributes, PTHREAD_CREATE_DETACHED) != 0) {
                pthread_attr_destroy(&attributes);
                javan_thread_rollback_live_root(value);
                javan_panic("Thread.start host create failed");
            }
            pthread_t native_thread;
            if (pthread_create(&native_thread, &attributes, javan_thread_host_start, value) != 0) {
                pthread_attr_destroy(&attributes);
                javan_thread_rollback_live_root(value);
                javan_panic("Thread.start host create failed");
            }
            pthread_attr_destroy(&attributes);
            #endif
        }

        static void javan_thread_set_scheduled_task(
            void* value,
            void* scheduled_executor,
            int schedule_mode,
            long long initial_delay_nanos,
            long long period_nanos
        ) {
            javan_thread* thread = javan_require_thread(value);
            thread->scheduled_executor = scheduled_executor;
            thread->schedule_mode = schedule_mode;
            thread->scheduled_first_run_started = 0;
            thread->scheduled_initial_delay_nanos = initial_delay_nanos;
            thread->scheduled_period_nanos = period_nanos;
        }

        void javan_scheduled_thread_pool_executor_schedule_into(
            void** result,
            void* value,
            void* runnable,
            long long delay,
            void* unit
        ) {
            if (result == NULL) {
                javan_panic("invalid scheduled executor result");
            }
            javan_runtime_lock_enter();
            *result = NULL;
            javan_runtime_lock_leave();
            void* executor_root = value;
            void* runnable_root = runnable;
            void* unit_root = unit;
            void** roots[] = {
                (void**) &executor_root,
                (void**) &runnable_root,
                (void**) &unit_root,
                result
            };
            javan_root_frame_push(roots, 4);
            javan_scheduled_thread_pool_executor_state* state = javan_scheduled_thread_pool_executor_checked(executor_root);
            if (state->closed != 0) {
                javan_panic("scheduled thread pool executor is closed");
            }
            if (state->thread_factory != NULL) {
                javan_virtual_thread_factory_new_thread_into(result, state->thread_factory, runnable_root);
            } else {
                javan_thread_new_virtual_into(result);
                javan_thread_set_target(*result, runnable_root);
            }
            javan_thread_set_scheduled_task(*result, executor_root, 1, javan_time_unit_to_nanos(unit_root, delay), 0LL);
            javan_thread_start(*result);
            javan_list_append_raw(state->threads, *result);
            javan_root_frame_pop(roots);
        }

        void* javan_scheduled_thread_pool_executor_schedule(void* value, void* runnable, long long delay, void* unit) {
            void* result = NULL;
            javan_scheduled_thread_pool_executor_schedule_into(&result, value, runnable, delay, unit);
            return result;
        }

        void javan_scheduled_thread_pool_executor_schedule_at_fixed_rate_into(
            void** result,
            void* value,
            void* runnable,
            long long initial_delay,
            long long period,
            void* unit
        ) {
            if (result == NULL) {
                javan_panic("invalid fixed-rate scheduled executor result");
            }
            javan_runtime_lock_enter();
            *result = NULL;
            javan_runtime_lock_leave();
            void* executor_root = value;
            void* runnable_root = runnable;
            void* unit_root = unit;
            void** roots[] = {
                (void**) &executor_root,
                (void**) &runnable_root,
                (void**) &unit_root,
                result
            };
            javan_root_frame_push(roots, 4);
            javan_scheduled_thread_pool_executor_state* state = javan_scheduled_thread_pool_executor_checked(executor_root);
            if (state->closed != 0) {
                javan_panic("scheduled thread pool executor is closed");
            }
            if (period <= 0LL) {
                javan_panic("non-positive scheduleAtFixedRate period");
            }
            if (state->thread_factory != NULL) {
                javan_virtual_thread_factory_new_thread_into(result, state->thread_factory, runnable_root);
            } else {
                javan_thread_new_virtual_into(result);
                javan_thread_set_target(*result, runnable_root);
            }
            javan_thread_set_scheduled_task(
                *result,
                executor_root,
                2,
                javan_time_unit_to_nanos(unit_root, initial_delay),
                javan_time_unit_to_nanos(unit_root, period)
            );
            javan_thread_start(*result);
            javan_list_append_raw(state->threads, *result);
            javan_root_frame_pop(roots);
        }

        void* javan_scheduled_thread_pool_executor_schedule_at_fixed_rate(
            void* value,
            void* runnable,
            long long initial_delay,
            long long period,
            void* unit
        ) {
            void* result = NULL;
            javan_scheduled_thread_pool_executor_schedule_at_fixed_rate_into(
                &result,
                value,
                runnable,
                initial_delay,
                period,
                unit
            );
            return result;
        }

        """;

    private static final String SOURCE_HEAP_ALLOC_SCHEDULE_FIXED_DELAY = """
        void javan_scheduled_thread_pool_executor_schedule_with_fixed_delay_into(
            void** result,
            void* value,
            void* runnable,
            long long initial_delay,
            long long delay,
            void* unit
        ) {
            if (result == NULL) {
                javan_panic("invalid fixed-delay scheduled executor result");
            }
            javan_runtime_lock_enter();
            *result = NULL;
            javan_runtime_lock_leave();
            void* executor_root = value;
            void* runnable_root = runnable;
            void* unit_root = unit;
            void** roots[] = {
                (void**) &executor_root,
                (void**) &runnable_root,
                (void**) &unit_root,
                result
            };
            javan_root_frame_push(roots, 4);
            javan_scheduled_thread_pool_executor_state* state = javan_scheduled_thread_pool_executor_checked(executor_root);
            if (state->closed != 0) {
                javan_panic("scheduled thread pool executor is closed");
            }
            if (delay <= 0LL) {
                javan_panic("non-positive scheduleWithFixedDelay delay");
            }
            if (state->thread_factory != NULL) {
                javan_virtual_thread_factory_new_thread_into(result, state->thread_factory, runnable_root);
            } else {
                javan_thread_new_virtual_into(result);
                javan_thread_set_target(*result, runnable_root);
            }
            javan_thread_set_scheduled_task(
                *result,
                executor_root,
                3,
                javan_time_unit_to_nanos(unit_root, initial_delay),
                javan_time_unit_to_nanos(unit_root, delay)
            );
            javan_thread_start(*result);
            javan_list_append_raw(state->threads, *result);
            javan_root_frame_pop(roots);
        }

        void* javan_scheduled_thread_pool_executor_schedule_with_fixed_delay(
            void* value,
            void* runnable,
            long long initial_delay,
            long long delay,
            void* unit
        ) {
            void* result = NULL;
            javan_scheduled_thread_pool_executor_schedule_with_fixed_delay_into(
                &result,
                value,
                runnable,
                initial_delay,
                delay,
                unit
            );
            return result;
        }

        """;

    private static final String SOURCE_HEAP_ALLOC_TAIL_CONTINUED = """
        void javan_scheduled_thread_pool_executor_shutdown(void* value) {
            javan_scheduled_thread_pool_executor_checked(value)->closed = 1;
        }

        int javan_scheduled_thread_pool_executor_await_termination(void* value, long long timeout, void* unit) {
            javan_scheduled_thread_pool_executor_state* state = javan_scheduled_thread_pool_executor_checked(value);
            long long timeout_nanos = javan_time_unit_to_nanos(unit, timeout);
            long long deadline = javan_system_nano_time() + timeout_nanos;
            while (1) {
                int all_done = 1;
                if (state->threads != NULL && state->threads->values != NULL) {
                    for (int index = 0; index < state->threads->length; index++) {
                        void* thread_value = state->threads->values[index];
                        if (thread_value != NULL && javan_thread_is_alive(thread_value) != 0) {
                            all_done = 0;
                            break;
                        }
                    }
                }
                if (all_done != 0) {
                    return 1;
                }
                if (javan_system_nano_time() >= deadline) {
                    return 0;
                }
                javan_sleep_micros(5000UL);
            }
        }

        void* javan_scheduled_thread_pool_executor_shutdown_now(void* value) {
            void* executor_root = value;
            void* result = NULL;
            void** roots[] = {
                (void**) &executor_root,
                (void**) &result
            };
            javan_root_frame_push(roots, 2);
            javan_scheduled_thread_pool_executor_state* state = javan_scheduled_thread_pool_executor_checked(executor_root);
            state->closed = 1;
            result = javan_list_new_with_capacity(0, 0);
            if (state->threads != NULL && state->threads->values != NULL) {
                for (int index = 0; index < state->threads->length; index++) {
                    void* thread_value = state->threads->values[index];
                    if (thread_value != NULL && javan_thread_is_alive(thread_value) != 0) {
                        javan_thread* thread = (javan_thread*) thread_value;
                        if (thread->schedule_mode != 0
                            && thread->scheduled_first_run_started == 0
                            && thread->target != NULL) {
                            javan_list_append_raw((javan_object_list*) result, thread->target);
                        }
                        javan_thread_interrupt(thread_value);
                    }
                }
            }
            javan_root_frame_pop(roots);
            return result;
        }

        int javan_thread_join_interruptible(void* value) {
            javan_thread* thread = javan_require_thread(value);
            javan_thread* current = javan_current_thread_object();
            if (thread == current) {
                javan_panic("Thread.join on current thread is not supported yet");
            }
            javan_runtime_lock_enter();
            javan_profile_thread_join_calls_value++;
            javan_runtime_lock_leave();
            while (1) {
                javan_runtime_lock_enter();
                int not_started = thread->started == 0;
                javan_runtime_lock_leave();
                int done = not_started != 0 || javan_thread_completion_is_signaled(thread) != 0;
                if (done != 0) {
                    return 0;
                }
                if (javan_thread_current_interrupted_peek() != 0) {
                    (void) javan_thread_interrupted();
                    javan_runtime_lock_enter();
                    javan_profile_thread_join_interruptions_value++;
                    javan_runtime_lock_leave();
                    return 1;
                }
                javan_sleep_micros(5000UL);
            }
        }

        int javan_thread_join_millis_nanos_interruptible(void* value, long long millis, int nanos) {
            if (millis < 0) {
                javan_panic("negative Thread.join millis");
            }
            if (nanos < 0 || nanos > 999999) {
                javan_panic("invalid Thread.join nanos");
            }
            if (millis == 0LL && nanos == 0) {
                return javan_thread_join_interruptible(value);
            }
            javan_thread* thread = javan_require_thread(value);
            javan_thread* current = javan_current_thread_object();
            if (thread == current) {
                javan_panic("Thread.join on current thread is not supported yet");
            }
            long long total_nanos = (millis * 1000000LL) + (long long) nanos;
            javan_runtime_lock_enter();
            javan_profile_thread_join_calls_value++;
            javan_runtime_lock_leave();
            long long started = javan_system_nano_time();
            while (1) {
                javan_runtime_lock_enter();
                int not_started = thread->started == 0;
                javan_runtime_lock_leave();
                int done = not_started != 0 || javan_thread_completion_is_signaled(thread) != 0;
                if (done != 0) {
                    return 0;
                }
                if (javan_thread_current_interrupted_peek() != 0) {
                    (void) javan_thread_interrupted();
                    javan_runtime_lock_enter();
                    javan_profile_thread_join_interruptions_value++;
                    javan_runtime_lock_leave();
                    return 1;
                }
                long long elapsed = javan_system_nano_time() - started;
                if (elapsed >= total_nanos) {
                    return 0;
                }
                long long remaining = total_nanos - elapsed;
                long long chunk_nanos = remaining > 5000000LL ? 5000000LL : remaining;
                if (chunk_nanos <= 0LL) {
                    return 0;
                }
                javan_sleep_micros((unsigned long) ((chunk_nanos + 999LL) / 1000LL));
            }
        }

        int javan_thread_join_millis_interruptible(void* value, long long millis) {
            if (millis < 0) {
                javan_panic("negative Thread.join millis");
            }
            if (millis == 0LL) {
                return javan_thread_join_interruptible(value);
            }
            return javan_thread_join_millis_nanos_interruptible(value, millis, 0);
        }

        void javan_thread_join(void* value) {
            javan_thread* thread = javan_require_thread(value);
            javan_thread* current = javan_current_thread_object();
            if (thread == current) {
                javan_panic("Thread.join on current thread is not supported yet");
            }
            javan_runtime_lock_enter();
            javan_profile_thread_join_calls_value++;
            javan_runtime_lock_leave();
            javan_thread_wait_for_completion(thread);
        }

        void javan_wait_for_non_current_threads(void) {
            void* next = NULL;
            void** javan_wait_for_non_current_threads_roots[] = { &next };
            javan_root_frame_push(javan_wait_for_non_current_threads_roots, 1);
            while (1) {
                javan_runtime_lock_enter();
                next = NULL;
                javan_thread* current = javan_current_thread_object();
                for (int index = 0; index < javan_thread_root_count_value; index++) {
                    void* candidate = javan_thread_roots_value[index];
                    if (candidate == NULL || candidate == (void*) current) {
                        continue;
                    }
                    javan_thread* thread = (javan_thread*) candidate;
                    if (thread->started != 0 && thread->completed == 0) {
                        next = candidate;
                        break;
                    }
                }
                javan_runtime_lock_leave();
                if (next == NULL) {
                    break;
                }
                javan_thread_join(next);
            }
            javan_runtime_lock_enter();
            next = NULL;
            javan_runtime_lock_leave();
            javan_root_frame_pop(javan_wait_for_non_current_threads_roots);
        }

        typedef JavanArrayHeader javan_array_header;

        typedef struct {
            int length;
            int element_size;
            int kind;
            int reserved;
            const char* class_name;
            void* values[];
        } javan_object_array;

        typedef struct {
            int length;
            int element_size;
            int kind;
            int reserved;
            const char* class_name;
            int values[];
        } javan_int_array;

        typedef struct {
            int length;
            int element_size;
            int kind;
            int reserved;
            const char* class_name;
            long long values[];
        } javan_long_array;

        typedef struct {
            int length;
            int element_size;
            int kind;
            int reserved;
            const char* class_name;
            float values[];
        } javan_float_array;

        typedef struct {
            int length;
            int element_size;
            int kind;
            int reserved;
            const char* class_name;
            double values[];
        } javan_double_array;

        typedef struct {
            int length;
            int element_size;
            int kind;
            int reserved;
            const char* class_name;
            signed char values[];
        } javan_byte_array;

        typedef struct {
            int length;
            int element_size;
            int kind;
            int reserved;
            const char* class_name;
            short values[];
        } javan_short_array;

        typedef struct {
            int length;
            int element_size;
            int kind;
            int reserved;
            const char* class_name;
            unsigned short values[];
        } javan_char_array;

        static JavanTypeDescriptor* javan_type_descriptor_for(int type_id) {
            for (int index = 0; index < javan_type_descriptor_count_value; index++) {
                if (javan_type_descriptors_value[index].type_id == type_id) {
                    return &javan_type_descriptors_value[index];
                }
            }
            return NULL;
        }

        static void javan_gc_mark_value(void* value);

        static void javan_gc_mark_object_fields(void* value, int type_id) {
            JavanTypeDescriptor* descriptor = javan_type_descriptor_for(type_id);
            if (descriptor == NULL || descriptor->object_field_count <= 0) {
                return;
            }
            for (int index = 0; index < descriptor->object_field_count; index++) {
                unsigned long offset = descriptor->object_field_offsets[index];
                void** field = (void**) (((char*) value) + offset);
                javan_gc_mark_value(*field);
            }
        }

        static void javan_gc_mark_object_array(javan_object_array* array) {
            if (array == NULL) {
                return;
            }
            for (int index = 0; index < array->length; index++) {
                javan_gc_mark_value(array->values[index]);
            }
        }

        static void javan_gc_mark_runtime_list(javan_object_list* list) {
            if (list == NULL || list->magic != JAVAN_OBJECT_LIST_MAGIC) {
                return;
            }
            javan_gc_mark_value((void*) list->backing);
            javan_gc_mark_value((void*) list->values);
            for (int index = 0; index < list->length; index++) {
                javan_gc_mark_value(list->values[index]);
            }
        }

        static void javan_gc_mark_runtime_map(javan_object_map* map) {
            if (map == NULL || map->magic != JAVAN_OBJECT_MAP_MAGIC) {
                return;
            }
            javan_gc_mark_value((void*) map->backing);
            javan_gc_mark_value((void*) map->keys);
            javan_gc_mark_value((void*) map->values);
            javan_gc_mark_value((void*) map->key_hashes);
            javan_gc_mark_value((void*) map->index_buckets);
            for (int index = 0; index < map->length; index++) {
                javan_gc_mark_value(map->keys[index]);
                javan_gc_mark_value(map->values[index]);
            }
        }

        static void javan_gc_mark_runtime_children(void* value, int runtime_kind) {
            if (value == NULL) {
                return;
            }
            if (runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_LIST) {
                javan_gc_mark_runtime_list((javan_object_list*) value);
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_ITERATOR) {
                javan_object_iterator* iterator = (javan_object_iterator*) value;
                if (iterator != NULL && iterator->magic == JAVAN_OBJECT_ITERATOR_MAGIC) {
                    javan_gc_mark_value((void*) iterator->list);
                    javan_gc_mark_value(iterator->last_value);
                    javan_gc_mark_value(iterator->next_value);
                    javan_gc_mark_value(iterator->next_key);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_SERVICE_LOADER) {
                javan_service_loader* loader = (javan_service_loader*) value;
                if (loader->magic == JAVAN_SERVICE_LOADER_MAGIC) {
                    javan_gc_mark_value(loader->providers);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_SERVICE_ITERATOR) {
                javan_service_iterator* iterator = (javan_service_iterator*) value;
                if (iterator->magic == JAVAN_SERVICE_ITERATOR_MAGIC) {
                    javan_gc_mark_value((void*) iterator->loader);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_MAP) {
                javan_gc_mark_runtime_map((javan_object_map*) value);
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_MAP_ENTRY) {
                javan_map_entry_state* entry = (javan_map_entry_state*) value;
                if (entry->magic == JAVAN_MAP_ENTRY_MAGIC) {
                    javan_gc_mark_value(entry->key);
                    javan_gc_mark_value(entry->value);
                    javan_gc_mark_value((void*) entry->backing);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_OPTIONAL) {
                javan_optional* optional = (javan_optional*) value;
                if (optional != NULL && optional->magic == JAVAN_OPTIONAL_MAGIC && optional->present != 0) {
                    javan_gc_mark_value(optional->value);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_MATERIALIZED_LAMBDA) {
                javan_materialized_lambda_state* state =
                    javan_materialized_lambda_wrapper_state_unlocked(value);
                if (state != NULL) {
                    struct javan_object_header* header = (struct javan_object_header*) value;
                    javan_gc_mark_value(header->_javan_runtime_state);
                } else {
                    state = javan_materialized_lambda_state_node_unlocked(value);
                    if (state == NULL) {
                        javan_panic("invalid materialized lambda metadata");
                    }
                    javan_gc_mark_value((void*) state->captures);
                    for (int index = 0; index < state->capture_count; index++) {
                        javan_gc_mark_value(state->captures[index]);
                    }
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_STRING_BUILDER) {
                javan_string_builder* builder = (javan_string_builder*) value;
                if (builder != NULL && builder->magic == JAVAN_STRING_BUILDER_MAGIC) {
                    javan_gc_mark_value((void*) builder->values);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_BUILDER
                || runtime_kind == JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_FACTORY) {
                javan_virtual_thread_name_state* state = (javan_virtual_thread_name_state*) value;
                if (state != NULL
                    && ((runtime_kind == JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_BUILDER
                    && state->magic == JAVAN_VIRTUAL_THREAD_BUILDER_MAGIC)
                    || (runtime_kind == JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_FACTORY
                    && state->magic == JAVAN_VIRTUAL_THREAD_FACTORY_MAGIC))) {
                    javan_gc_mark_value(state->fixed_name);
                    javan_gc_mark_value(state->counter_prefix);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_VIRTUAL_THREAD_EXECUTOR) {
                javan_virtual_thread_executor_state* state = (javan_virtual_thread_executor_state*) value;
                if (state != NULL && state->magic == JAVAN_VIRTUAL_THREAD_EXECUTOR_MAGIC) {
                    javan_gc_mark_value(state->factory);
                    javan_gc_mark_value((void*) state->threads);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_SCHEDULED_THREAD_POOL_EXECUTOR) {
                javan_scheduled_thread_pool_executor_state* state = (javan_scheduled_thread_pool_executor_state*) value;
                if (state != NULL && state->magic == JAVAN_SCHEDULED_THREAD_POOL_EXECUTOR_MAGIC) {
                    javan_gc_mark_value(state->thread_factory);
                    javan_gc_mark_value(state->rejected_execution_handler);
                    javan_gc_mark_value((void*) state->threads);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_ATOMIC_REFERENCE) {
                javan_atomic_reference_state* state = (javan_atomic_reference_state*) value;
                if (state != NULL && state->magic == JAVAN_ATOMIC_REFERENCE_MAGIC) {
                    javan_gc_mark_value(state->value);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_INET_ADDRESS) {
                javan_inet_address* address = (javan_inet_address*) value;
                if (address != NULL && address->magic == JAVAN_INET_ADDRESS_MAGIC) {
                    javan_gc_mark_value((void*) address->host_address);
                    javan_gc_mark_value((void*) address->host_name);
                    javan_gc_mark_value((void*) address->canonical_host_name);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_INET_SOCKET_ADDRESS) {
                javan_inet_socket_address* address = (javan_inet_socket_address*) value;
                if (address != NULL && address->magic == JAVAN_INET_SOCKET_ADDRESS_MAGIC) {
                    javan_gc_mark_value((void*) address->address);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_SOCKET) {
                javan_socket* socket = (javan_socket*) value;
                if (socket != NULL && socket->magic == JAVAN_SOCKET_MAGIC) {
                    javan_gc_mark_value((void*) socket->local_address);
                    javan_gc_mark_value((void*) socket->remote_address);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_SERVER_SOCKET) {
                javan_server_socket* socket = (javan_server_socket*) value;
                if (socket != NULL && socket->magic == JAVAN_SERVER_SOCKET_MAGIC) {
                    javan_gc_mark_value((void*) socket->local_address);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_SOCKET_INPUT_STREAM) {
                javan_socket_input_stream_value* stream = (javan_socket_input_stream_value*) value;
                if (stream != NULL && stream->magic == JAVAN_SOCKET_INPUT_STREAM_MAGIC) {
                    javan_gc_mark_value((void*) stream->socket);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_SOCKET_OUTPUT_STREAM) {
                javan_socket_output_stream_value* stream = (javan_socket_output_stream_value*) value;
                if (stream != NULL && stream->magic == JAVAN_SOCKET_OUTPUT_STREAM_MAGIC) {
                    javan_gc_mark_value((void*) stream->socket);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_RESOURCE_INPUT_STREAM) {
                javan_byte_input_stream_value* stream = (javan_byte_input_stream_value*) value;
                if (stream != NULL && stream->magic == JAVAN_RESOURCE_INPUT_STREAM_MAGIC) {
                    javan_gc_mark_value(stream->bytes);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_URI) {
                javan_uri_value* uri = (javan_uri_value*) value;
                if (uri != NULL && uri->magic == JAVAN_URI_MAGIC) {
                    javan_gc_mark_value((void*) uri->scheme);
                    javan_gc_mark_value((void*) uri->host);
                    javan_gc_mark_value((void*) uri->target);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_HTTP_REQUEST_BUILDER) {
                javan_http_request_builder_value* builder = (javan_http_request_builder_value*) value;
                if (builder != NULL && builder->magic == JAVAN_HTTP_REQUEST_BUILDER_MAGIC) {
                    javan_gc_mark_value((void*) builder->uri);
                    javan_gc_mark_value((void*) builder->headers);
                    javan_gc_mark_value(builder->body);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_HTTP_REQUEST) {
                javan_http_request_value* request = (javan_http_request_value*) value;
                if (request != NULL && request->magic == JAVAN_HTTP_REQUEST_MAGIC) {
                    javan_gc_mark_value((void*) request->uri);
                    javan_gc_mark_value((void*) request->headers);
                    javan_gc_mark_value(request->body);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_HTTP_BODY_PUBLISHER) {
                javan_http_body_publisher_value* publisher = (javan_http_body_publisher_value*) value;
                if (publisher != NULL && publisher->magic == JAVAN_HTTP_BODY_PUBLISHER_MAGIC) {
                    javan_gc_mark_value(publisher->value);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_HTTP_RESPONSE) {
                javan_http_response_value* response = (javan_http_response_value*) value;
                if (response != NULL && response->magic == JAVAN_HTTP_RESPONSE_MAGIC) {
                    javan_gc_mark_value((void*) response->body);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_HTTP_SERVER) {
                javan_http_server_value* server = (javan_http_server_value*) value;
                if (server != NULL && server->magic == JAVAN_HTTP_SERVER_MAGIC) {
                    javan_gc_mark_value((void*) server->socket);
                    javan_gc_mark_value((void*) server->path);
                    javan_gc_mark_value(server->handler);
                    javan_gc_mark_value(server->worker);
                    javan_gc_mark_value(server->active_exchange);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_HTTP_EXCHANGE) {
                javan_http_exchange_value* exchange = (javan_http_exchange_value*) value;
                if (exchange != NULL && exchange->magic == JAVAN_HTTP_EXCHANGE_MAGIC) {
                    javan_gc_mark_value((void*) exchange->socket);
                    javan_gc_mark_value(exchange->request_method);
                    javan_gc_mark_value(exchange->request_uri);
                    javan_gc_mark_value(exchange->request_headers);
                    javan_gc_mark_value(exchange->request_body);
                    javan_gc_mark_value(exchange->response_body);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_HTTP_HEADERS) {
                javan_http_headers_value* headers = (javan_http_headers_value*) value;
                if (headers != NULL && headers->magic == JAVAN_HTTP_HEADERS_MAGIC) {
                    javan_gc_mark_value(headers->request);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_HTTP_EXCHANGE_INPUT_STREAM) {
                javan_byte_input_stream_value* stream = (javan_byte_input_stream_value*) value;
                if (stream != NULL && stream->magic == JAVAN_HTTP_EXCHANGE_INPUT_STREAM_MAGIC) {
                    javan_gc_mark_value(stream->bytes);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_HTTP_CONTEXT) {
                javan_http_context_value* context = (javan_http_context_value*) value;
                if (context != NULL && context->magic == JAVAN_HTTP_CONTEXT_MAGIC) {
                    javan_gc_mark_value((void*) context->server);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_HTTP_EXCHANGE_OUTPUT_STREAM) {
                javan_http_exchange_output_stream_value* stream = (javan_http_exchange_output_stream_value*) value;
                if (stream != NULL && stream->magic == JAVAN_HTTP_EXCHANGE_OUTPUT_STREAM_MAGIC) {
                    javan_gc_mark_value((void*) stream->exchange);
                }
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_PROCESS_RESULT) {
                javan_process_result* result = (javan_process_result*) value;
                javan_gc_mark_value(result->stdout_value);
                javan_gc_mark_value(result->stderr_value);
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_THROWABLE_STATE) {
                javan_throwable_state* state = (javan_throwable_state*) value;
                javan_gc_mark_value(state->pending_throwable_object);
                javan_gc_mark_value(state->pending_throwable_message);
                javan_gc_mark_value(state->pending_throwable_cause);
            } else if (runtime_kind == JAVAN_RUNTIME_KIND_CAUGHT_THROWABLE) {
                javan_caught_throwable* caught = (javan_caught_throwable*) value;
                javan_gc_mark_value(caught->throwable_message);
                javan_gc_mark_value(caught->throwable_cause);
            }
        }

        static void javan_gc_mark_value(void* value) {
            if (value == NULL) {
                return;
            }
            javan_allocation_node* node = javan_find_allocation_locked(value, NULL);
            if (node == NULL) {
                return;
            }
            if (node->mark != 0) {
                return;
            }
            node->mark = 1;
            if (javan_gc_mark_worklist_length == javan_gc_mark_worklist_capacity) {
                if (javan_gc_mark_worklist_capacity > INT_MAX / 2) {
                    javan_gc_collecting = 0;
                    javan_runtime_lock_leave();
                    javan_panic("out of memory");
                }
                int next_capacity = javan_gc_mark_worklist_capacity == 0
                    ? 256
                    : javan_gc_mark_worklist_capacity * 2;
                if ((unsigned long) next_capacity
                    > ULONG_MAX / (unsigned long) sizeof(javan_allocation_node*)) {
                    javan_gc_collecting = 0;
                    javan_runtime_lock_leave();
                    javan_panic("out of memory");
                }
                unsigned long bytes = (unsigned long) next_capacity
                    * (unsigned long) sizeof(javan_allocation_node*);
                javan_allocation_node** next = (javan_allocation_node**) realloc(javan_gc_mark_worklist, bytes);
                if (next == NULL) {
                    javan_gc_collecting = 0;
                    javan_runtime_lock_leave();
                    javan_panic("out of memory");
                }
                javan_gc_mark_worklist = next;
                javan_gc_mark_worklist_capacity = next_capacity;
            }
            javan_gc_mark_worklist[javan_gc_mark_worklist_length++] = node;
        }

        static void javan_gc_mark_children(javan_allocation_node* node) {
            if (node->kind == JAVAN_HEAP_KIND_OBJECT) {
                javan_gc_mark_object_fields(node->value, node->type_id);
                if (node->type_id > 0) {
                    struct javan_object_header* header = (struct javan_object_header*) node->value;
                    javan_gc_mark_value(header->_javan_runtime_state);
                }
                if (node->type_id == JAVAN_TYPE_JAVA_LANG_THREAD) {
                    javan_gc_mark_value(((javan_thread*) node->value)->name);
                    javan_gc_mark_value(((javan_thread*) node->value)->throwable_state);
                    javan_gc_mark_value(((javan_thread*) node->value)->target);
                    javan_gc_mark_value(((javan_thread*) node->value)->scheduled_executor);
                    javan_gc_mark_value(((javan_thread*) node->value)->thread_locals);
                }
                return;
            }
            if (node->kind == JAVAN_HEAP_KIND_ARRAY && node->type_id == JAVAN_ARRAY_KIND_OBJECT) {
                javan_gc_mark_object_array((javan_object_array*) node->value);
                return;
            }
            if (node->kind == JAVAN_HEAP_KIND_RUNTIME) {
                javan_gc_mark_runtime_children(node->value, node->runtime_kind);
            }
        }

        static void javan_gc_drain_marks(void) {
            while (javan_gc_mark_worklist_length > 0) {
                javan_allocation_node* node = javan_gc_mark_worklist[--javan_gc_mark_worklist_length];
                javan_gc_mark_children(node);
            }
        }

        static void javan_gc_mark_static_roots(void) {
            for (int index = 0; index < javan_static_root_count_value; index++) {
                void** slot = javan_static_roots_value[index];
                if (slot != NULL) {
                    javan_gc_mark_value(*slot);
                }
            }
            javan_gc_mark_object_handles();
        }

        static void javan_gc_mark_thread_roots(void) {
            for (int index = 0; index < javan_thread_root_count_value; index++) {
                javan_gc_mark_value(javan_thread_roots_value[index]);
            }
        }

        static void javan_gc_mark_registered_thread_frame_roots(void) {
            for (int index = 0; index < javan_thread_root_count_value; index++) {
                javan_root_frame*** frame_head_slot = &javan_thread_root_frame_heads_value[index];
                if (frame_head_slot == NULL || *frame_head_slot == NULL) {
                    continue;
                }
                javan_root_frame* frame = **frame_head_slot;
                while (frame != NULL) {
                    for (int next = 0; next < frame->count; next++) {
                        void** slot = frame->roots[next];
                        if (slot != NULL) {
                            javan_gc_mark_value(*slot);
                        }
                    }
                    frame = frame->next;
                }
            }
        }

        static void javan_gc_mark_frame_roots(void) {
            javan_root_frame* frame = javan_root_frames_value;
            while (frame != NULL) {
                for (int index = 0; index < frame->count; index++) {
                    void** slot = frame->roots[index];
                    if (slot != NULL) {
                        javan_gc_mark_value(*slot);
                    }
                }
                frame = frame->next;
            }
        }

        static void javan_gc_clear_marks(void) {
            javan_allocation_node* node = javan_allocations;
            while (node != NULL) {
                node->mark = 0;
                node = node->next;
            }
        }

        static void javan_gc_sweep_unmarked(void) {
            javan_allocation_node* previous = NULL;
            javan_allocation_node* node = javan_allocations;
            while (node != NULL) {
                javan_allocation_node* next = node->next;
                if (node->collectible != 0 && node->mark == 0) {
                    if (node->kind == JAVAN_HEAP_KIND_OBJECT) {
                        if (node->type_id == JAVAN_TYPE_JAVA_LANG_THREAD) {
                            javan_release_thread_native_state((javan_thread*) node->value);
                        }
                        javan_object_registry_remove(node->value);
                    }
                    if (previous == NULL) {
                        javan_allocations = next;
                    } else {
                        previous->next = next;
                    }
                    javan_allocation_cache_remove(node->value);
                    javan_allocation_registry_remove(node->value);
                    unsigned long size = node->size;
                    void* base = node->base;
                    free(node);
                    free(base);
                    javan_account_free(size);
                    javan_gc_collected_allocations_value++;
                    javan_gc_collected_bytes_value += size;
                } else {
                    previous = node;
                }
                node = next;
            }
        }

        void javan_gc_collect(void) {
            javan_runtime_lock_enter();
            if (javan_gc_enabled_value == 0 || javan_gc_collecting != 0 || javan_allocator_cleaning != 0) {
                javan_runtime_lock_leave();
                return;
            }
            javan_gc_collecting = 1;
            javan_gc_collection_count_value++;
            javan_gc_mark_worklist_length = 0;
            javan_gc_clear_marks();
            javan_gc_mark_static_roots();
            javan_gc_mark_thread_roots();
            javan_gc_mark_registered_thread_frame_roots();
            javan_gc_mark_frame_roots();
            javan_gc_drain_marks();
            javan_gc_sweep_unmarked();
            javan_adaptive_gc_rearm();
            javan_gc_collecting = 0;
            javan_heap_maybe_validate();
            javan_runtime_lock_leave();
        }

        static void javan_gc_safe_point_init(void) {
            if (javan_gc_safe_point_initialized != 0) {
                return;
            }
            javan_gc_safe_point_initialized = 1;
            const char* value = getenv("JAVAN_GC_SAFEPOINT_INTERVAL");
            if (value == NULL || value[0] == '\\0') {
                return;
            }
            char* end = NULL;
            unsigned long interval = strtoul(value, &end, 10);
            if (end == value || interval == 0) {
                interval = 1;
            }
            javan_gc_safe_point_interval = interval;
        }

        void javan_gc_safe_point(void) {
            if (javan_gc_enabled_value == 0 || javan_allocator_cleaning != 0) {
                return;
            }
            javan_runtime_lock_enter();
            javan_gc_safe_point_init();
            if (javan_gc_safe_point_interval == 0) {
                javan_runtime_lock_leave();
                return;
            }
            javan_gc_safe_point_ticks++;
            if ((javan_gc_safe_point_ticks % javan_gc_safe_point_interval) == 0) {
                javan_gc_collect();
            }
            javan_runtime_lock_leave();
        }
        """;
    private static final String SOURCE_ARRAYS = """
        static void javan_array_init(javan_array_header* array, int length, int element_size, int kind, const char* class_name) {
            array->length = length;
            array->element_size = element_size;
            array->kind = kind;
            array->reserved = 0;
            /* Generated array class metadata is borrowed for process lifetime. */
            array->class_name = class_name;
            javan_update_allocation_metadata((void*) array, JAVAN_HEAP_KIND_ARRAY, kind);
            javan_update_array_class_name((void*) array, class_name);
        }

        static unsigned long javan_array_allocation_size(unsigned long header_size, int length, unsigned long element_size) {
            if (length < 0) {
                javan_panic("negative array length");
            }
            if (element_size > 0 && (unsigned long) length > (ULONG_MAX - header_size) / element_size) {
                javan_panic("array allocation too large");
            }
            return header_size + ((unsigned long) length * element_size);
        }

        void* javan_object_array_new(int length, const char* class_name) {
            unsigned long size = javan_array_allocation_size(sizeof(javan_object_array), length, sizeof(void*));
            javan_object_array* array = (javan_object_array*) javan_alloc(size);
            if (class_name == NULL || class_name[0] == '\\0') {
                javan_panic("invalid object array class name");
            }
            javan_array_init((javan_array_header*) array, length, sizeof(void*), JAVAN_ARRAY_KIND_OBJECT, class_name);
            return array;
        }

        void* javan_int_array_new(int length) {
            unsigned long size = javan_array_allocation_size(sizeof(javan_int_array), length, sizeof(int));
            javan_int_array* array = (javan_int_array*) javan_alloc(size);
            javan_array_init((javan_array_header*) array, length, sizeof(int), JAVAN_ARRAY_KIND_INT, "[I");
            return array;
        }

        void* javan_long_array_new(int length) {
            unsigned long size = javan_array_allocation_size(sizeof(javan_long_array), length, sizeof(long long));
            javan_long_array* array = (javan_long_array*) javan_alloc(size);
            javan_array_init((javan_array_header*) array, length, sizeof(long long), JAVAN_ARRAY_KIND_LONG, "[J");
            return array;
        }

        void* javan_float_array_new(int length) {
            unsigned long size = javan_array_allocation_size(sizeof(javan_float_array), length, sizeof(float));
            javan_float_array* array = (javan_float_array*) javan_alloc(size);
            javan_array_init((javan_array_header*) array, length, sizeof(float), JAVAN_ARRAY_KIND_FLOAT, "[F");
            return array;
        }

        void* javan_double_array_new(int length) {
            unsigned long size = javan_array_allocation_size(sizeof(javan_double_array), length, sizeof(double));
            javan_double_array* array = (javan_double_array*) javan_alloc(size);
            javan_array_init((javan_array_header*) array, length, sizeof(double), JAVAN_ARRAY_KIND_DOUBLE, "[D");
            return array;
        }

        void* javan_byte_array_new(int length) {
            unsigned long size = javan_array_allocation_size(sizeof(javan_byte_array), length, sizeof(signed char));
            javan_byte_array* array = (javan_byte_array*) javan_alloc(size);
            javan_array_init((javan_array_header*) array, length, sizeof(signed char), JAVAN_ARRAY_KIND_BYTE, "[B");
            return array;
        }

        void* javan_boolean_array_new(int length) {
            unsigned long size = javan_array_allocation_size(sizeof(javan_byte_array), length, sizeof(signed char));
            javan_byte_array* array = (javan_byte_array*) javan_alloc(size);
            javan_array_init((javan_array_header*) array, length, sizeof(signed char), JAVAN_ARRAY_KIND_BOOLEAN, "[Z");
            return array;
        }

        void* javan_short_array_new(int length) {
            unsigned long size = javan_array_allocation_size(sizeof(javan_short_array), length, sizeof(short));
            javan_short_array* array = (javan_short_array*) javan_alloc(size);
            javan_array_init((javan_array_header*) array, length, sizeof(short), JAVAN_ARRAY_KIND_SHORT, "[S");
            return array;
        }

        void* javan_char_array_new(int length) {
            unsigned long size = javan_array_allocation_size(sizeof(javan_char_array), length, sizeof(unsigned short));
            javan_char_array* array = (javan_char_array*) javan_alloc(size);
            javan_array_init((javan_array_header*) array, length, sizeof(unsigned short), JAVAN_ARRAY_KIND_CHAR, "[C");
            return array;
        }

        void javan_character_to_chars_into(void** result, int value) {
            if (result == NULL) {
                javan_panic("invalid character array result");
            }
            javan_runtime_lock_enter();
            *result = NULL;
            if (!javan_character_is_valid_code_point(value)) {
                javan_pending_throw("java/lang/IllegalArgumentException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            int length = javan_character_char_count(value);
            javan_char_array* chars = (javan_char_array*) javan_char_array_new(length);
            *result = chars;
            if (length == 1) {
                chars->values[0] = (unsigned short) value;
            } else {
                chars->values[0] = (unsigned short) javan_character_high_surrogate(value);
                chars->values[1] = (unsigned short) javan_character_low_surrogate(value);
            }
            javan_runtime_lock_leave();
        }

        void* javan_character_to_chars(int value) {
            void* result = NULL;
            javan_character_to_chars_into(&result, value);
            return result;
        }

        static int javan_character_array_code_point_at_valid(javan_char_array* chars, int index, int limit) {
            int first = chars->values[index];
            if (javan_character_is_high_surrogate(first) && index + 1 < limit) {
                int second = chars->values[index + 1];
                if (javan_character_is_low_surrogate(second)) return javan_character_to_code_point(first, second);
            }
            return first;
        }

        static int javan_character_array_code_point_before_valid(javan_char_array* chars, int index, int start) {
            int last = chars->values[index - 1];
            if (javan_character_is_low_surrogate(last) && index - 1 > start) {
                int previous = chars->values[index - 2];
                if (javan_character_is_high_surrogate(previous)) return javan_character_to_code_point(previous, last);
            }
            return last;
        }

        int javan_character_array_code_point_at(void* value, int index) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_char_array* chars = (javan_char_array*) value;
            if (index < 0 || index >= chars->length) {
                javan_pending_throw("java/lang/ArrayIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return javan_character_array_code_point_at_valid(chars, index, chars->length);
        }

        int javan_character_array_code_point_before(void* value, int index) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_char_array* chars = (javan_char_array*) value;
            if (index <= 0 || index > chars->length) {
                javan_pending_throw("java/lang/ArrayIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return javan_character_array_code_point_before_valid(chars, index, 0);
        }

        int javan_character_array_code_point_at_limit(void* value, int index, int limit) {
            if (index >= limit || index < 0) {
                javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_char_array* chars = (javan_char_array*) value;
            if (limit > chars->length) {
                javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return javan_character_array_code_point_at_valid(chars, index, limit);
        }

        int javan_character_array_code_point_before_start(void* value, int index, int start) {
            if (index <= start || start < 0) {
                javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_char_array* chars = (javan_char_array*) value;
            if (index > chars->length) {
                javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return javan_character_array_code_point_before_valid(chars, index, start);
        }

        int javan_character_array_code_point_count(void* value, int offset, int count) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_char_array* chars = (javan_char_array*) value;
            if (offset < 0 || count < 0 || offset > chars->length || count > chars->length - offset) {
                javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            int end = offset + count;
            int result = count;
            for (int i = offset; i < end; i++) {
                if (javan_character_is_high_surrogate(chars->values[i]) && i + 1 < end
                    && javan_character_is_low_surrogate(chars->values[i + 1])) {
                    result--;
                    i++;
                }
            }
            return result;
        }

        int javan_character_array_offset_by_code_points(void* value, int start, int count, int index, int distance) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_char_array* chars = (javan_char_array*) value;
            if (start < 0 || count < 0 || start > chars->length || count > chars->length - start
                || index < start || index > start + count) {
                javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            int end = start + count;
            int position = index;
            int remaining = distance;
            while (remaining > 0 && position < end) {
                int first = chars->values[position++];
                if (javan_character_is_high_surrogate(first) && position < end
                    && javan_character_is_low_surrogate(chars->values[position])) position++;
                remaining--;
            }
            while (remaining < 0 && position > start) {
                int last = chars->values[--position];
                if (javan_character_is_low_surrogate(last) && position > start
                    && javan_character_is_high_surrogate(chars->values[position - 1])) position--;
                remaining++;
            }
            if (remaining != 0) {
                javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return position;
        }

        int javan_character_write_chars(int value, void* destination, int index) {
            if (!javan_character_is_valid_code_point(value)) {
                javan_pending_throw("java/lang/IllegalArgumentException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            if (destination == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_char_array* chars = (javan_char_array*) destination;
            if (value <= 0xffff) {
                if (index < 0 || index >= chars->length) {
                    javan_pending_throw("java/lang/ArrayIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    return 0;
                }
                chars->values[index] = (unsigned short) value;
                return 1;
            }
            if (index == INT_MAX || index + 1 < 0 || index + 1 >= chars->length) {
                javan_pending_throw("java/lang/ArrayIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            chars->values[index + 1] = (unsigned short) javan_character_low_surrogate(value);
            if (index < 0 || index >= chars->length) {
                javan_pending_throw("java/lang/ArrayIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            chars->values[index] = (unsigned short) javan_character_high_surrogate(value);
            return 2;
        }

        static javan_array_header* javan_array_checked(void* array) {
            if (array == NULL) {
                javan_panic("null array");
            }
            return (javan_array_header*) array;
        }

        static void javan_array_kind_checked(javan_array_header* array, int expected_kind);

        static void javan_os_random_bytes(unsigned char* target, int length) {
            if (length < 0 || (length > 0 && target == NULL)) {
                javan_panic("invalid OS entropy target");
            }
            if (length == 0) {
                return;
            }
        #if defined(_WIN32)
            HMODULE library = LoadLibraryA("bcrypt.dll");
            if (library == NULL) {
                javan_panic("could not load Windows system entropy");
            }
            typedef LONG (WINAPI *javan_bcrypt_gen_random_fn)(void*, unsigned char*, ULONG, ULONG);
            javan_bcrypt_gen_random_fn generate =
                (javan_bcrypt_gen_random_fn) (void*) GetProcAddress(library, "BCryptGenRandom");
            if (generate == NULL) {
                FreeLibrary(library);
                javan_panic("could not resolve Windows system entropy");
            }
            LONG status = generate(NULL, target, (ULONG) length, 0x00000002UL);
            FreeLibrary(library);
            if (status < 0) {
                javan_panic("could not read Windows system entropy");
            }
        #else
            int descriptor;
            do {
                descriptor = open("/dev/urandom", O_RDONLY);
            } while (descriptor < 0 && errno == EINTR);
            if (descriptor < 0) {
                javan_panic("could not open OS entropy");
            }
            int offset = 0;
            while (offset < length) {
                ssize_t count = read(descriptor, target + offset, (size_t) (length - offset));
                if (count > 0) {
                    offset += (int) count;
                } else if (count < 0 && errno == EINTR) {
                    continue;
                } else {
                    close(descriptor);
                    javan_panic("could not read OS entropy");
                }
            }
            close(descriptor);
        #endif
        }

        static void javan_secure_random_check(void* value) {
            if (value == NULL || ((javan_secure_random_state*) value)->magic != JAVAN_SECURE_RANDOM_MAGIC) {
                javan_panic("invalid SecureRandom state");
            }
        }

        void javan_secure_random_next_bytes(void* value, void* array) {
            javan_secure_random_check(value);
            javan_byte_array* bytes = (javan_byte_array*) javan_array_checked(array);
            javan_array_kind_checked((javan_array_header*) bytes, JAVAN_ARRAY_KIND_BYTE);
            javan_os_random_bytes((unsigned char*) bytes->values, bytes->length);
        }

        void javan_secure_random_next_bytes_java(void* value, void* array) {
            if (value == NULL || array == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return;
            }
            javan_secure_random_next_bytes(value, array);
        }

        int javan_secure_random_next_int_java(void* value) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return javan_secure_random_next_int(value);
        }

        int javan_secure_random_next_int_bound_java(void* value, int bound) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            if (bound <= 0) {
                javan_pending_throw("java/lang/IllegalArgumentException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return javan_secure_random_next_int_bound(value, bound);
        }

        int javan_secure_random_use_builtin(void* value) {
            if (value == NULL) return 1;
            javan_allocation_metadata allocation;
            return javan_find_allocation(value, &allocation) != 0
                && allocation.kind == JAVAN_HEAP_KIND_RUNTIME
                && allocation.runtime_kind == JAVAN_RUNTIME_KIND_SECURE_RANDOM;
        }

        long long javan_secure_random_next_long_java(void* value) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return javan_secure_random_next_long(value);
        }

        void javan_secure_random_require_random(void* value) {
            javan_allocation_metadata allocation;
            if (javan_find_allocation(value, &allocation) == 0
                || allocation.kind != JAVAN_HEAP_KIND_RUNTIME
                || allocation.runtime_kind != JAVAN_RUNTIME_KIND_SECURE_RANDOM) {
                javan_panic("unsupported Random receiver or RandomGenerator receiver; only SecureRandom is supported");
            }
        }

        void javan_secure_random_next_bytes_as_random(void* value, void* array) {
            javan_secure_random_require_random(value);
            javan_secure_random_next_bytes(value, array);
        }

        void javan_secure_random_seed_into(void** result, int length) {
            if (result == NULL) {
                javan_panic("invalid SecureRandom seed result");
            }
            const unsigned long size = javan_array_allocation_size(sizeof(javan_byte_array), length, sizeof(signed char));
            javan_byte_array* bytes = (javan_byte_array*) javan_alloc_rooted(size, result);
            javan_array_init((javan_array_header*) bytes, length, sizeof(signed char), JAVAN_ARRAY_KIND_BYTE, "[B");
            javan_os_random_bytes((unsigned char*) bytes->values, length);
        }

        static int javan_secure_random_signed_int(uint32_t bits) {
            if (bits <= INT32_MAX) {
                return (int) bits;
            }
            return -1 - (int) (UINT32_MAX - bits);
        }

        static uint32_t javan_secure_random_in_range(uint32_t range) {
            /* Discard the incomplete prefix before reducing to avoid modulo bias. */
            const uint32_t threshold = ((UINT32_MAX % range) + 1U) % range;
            uint32_t bits;
            do {
                javan_os_random_bytes((unsigned char*) &bits, sizeof(bits));
            } while (bits < threshold);
            return bits % range;
        }

        int javan_secure_random_next_int(void* value) {
            javan_secure_random_check(value);
            uint32_t bits;
            javan_os_random_bytes((unsigned char*) &bits, sizeof(bits));
            return javan_secure_random_signed_int(bits);
        }

        int javan_secure_random_next_int_bound(void* value, int bound) {
            javan_secure_random_check(value);
            if (bound <= 0) {
                javan_panic("invalid SecureRandom bound");
            }
            return (int) javan_secure_random_in_range((uint32_t) bound);
        }

        int javan_secure_random_next_int_range(void* value, int origin, int bound) {
            javan_secure_random_check(value);
            if (origin >= bound) {
                javan_panic("invalid SecureRandom range");
            }
            const uint32_t range = (uint32_t) bound - (uint32_t) origin;
            const uint32_t bits = (uint32_t) origin + javan_secure_random_in_range(range);
            return javan_secure_random_signed_int(bits);
        }

        static long long javan_secure_random_signed_long(uint64_t bits) {
            if (bits <= INT64_MAX) {
                return (long long) bits;
            }
            return -1LL - (long long) (UINT64_MAX - bits);
        }

        static uint64_t javan_secure_random_long_in_range(uint64_t range) {
            const uint64_t threshold = ((UINT64_MAX % range) + UINT64_C(1)) % range;
            uint64_t bits;
            do {
                javan_os_random_bytes((unsigned char*) &bits, sizeof(bits));
            } while (bits < threshold);
            return bits % range;
        }

        long long javan_secure_random_next_long(void* value) {
            javan_secure_random_check(value);
            uint64_t bits;
            javan_os_random_bytes((unsigned char*) &bits, sizeof(bits));
            return javan_secure_random_signed_long(bits);
        }

        long long javan_secure_random_next_long_bound(void* value, long long bound) {
            javan_secure_random_check(value);
            if (bound <= 0) {
                javan_panic("invalid SecureRandom bound");
            }
            return (long long) javan_secure_random_long_in_range((uint64_t) bound);
        }

        long long javan_secure_random_next_long_range(void* value, long long origin, long long bound) {
            javan_secure_random_check(value);
            if (origin >= bound) {
                javan_panic("invalid SecureRandom range");
            }
            const uint64_t range = (uint64_t) bound - (uint64_t) origin;
            const uint64_t bits = (uint64_t) origin + javan_secure_random_long_in_range(range);
            return javan_secure_random_signed_long(bits);
        }

        int javan_secure_random_next_boolean(void* value) {
            javan_secure_random_check(value);
            uint32_t bits;
            javan_os_random_bytes((unsigned char*) &bits, sizeof(bits));
            return (int) (bits >> 31);
        }

        float javan_secure_random_next_float(void* value) {
            javan_secure_random_check(value);
            uint32_t bits;
            javan_os_random_bytes((unsigned char*) &bits, sizeof(bits));
            return (float) (bits >> 8) * 0x1.0p-24f;
        }

        double javan_secure_random_next_double(void* value) {
            javan_secure_random_check(value);
            uint64_t bits;
            javan_os_random_bytes((unsigned char*) &bits, sizeof(bits));
            return (double) (bits >> 11) * 0x1.0p-53;
        }

        int javan_secure_random_float_range_valid(float origin, float bound) {
            return isfinite(origin) && isfinite(bound) && origin < bound;
        }

        int javan_secure_random_double_range_valid(double origin, double bound) {
            return isfinite(origin) && isfinite(bound) && origin < bound;
        }

        float javan_secure_random_next_float_range(void* value, float origin, float bound) {
            const float unit = javan_secure_random_next_float(value);
            const float span = bound - origin;
            float result = isfinite(span) ? origin + unit * span : (1.0f - unit) * origin + unit * bound;
            if (result >= bound) {
                uint32_t bits;
                memcpy(&bits, &bound, sizeof(bits));
                if ((bits & UINT32_C(0x7fffffff)) == 0U) {
                    bits = UINT32_C(0x80000001);
                } else if ((bits & UINT32_C(0x80000000)) != 0U) {
                    bits++;
                } else {
                    bits--;
                }
                memcpy(&result, &bits, sizeof(result));
            }
            return result;
        }

        double javan_secure_random_next_double_range(void* value, double origin, double bound) {
            const double unit = javan_secure_random_next_double(value);
            const double span = bound - origin;
            double result = isfinite(span) ? origin + unit * span : (1.0 - unit) * origin + unit * bound;
            if (result >= bound) {
                uint64_t bits;
                memcpy(&bits, &bound, sizeof(bits));
                if ((bits & UINT64_C(0x7fffffffffffffff)) == 0U) {
                    bits = UINT64_C(0x8000000000000001);
                } else if ((bits & UINT64_C(0x8000000000000000)) != 0U) {
                    bits++;
                } else {
                    bits--;
                }
                memcpy(&result, &bits, sizeof(result));
            }
            return result;
        }

        void* javan_uuid_random(void) {
            javan_uuid_state* uuid = (javan_uuid_state*) javan_alloc(sizeof(javan_uuid_state));
            uuid->magic = JAVAN_UUID_MAGIC;
            uuid->reserved0 = 0;
            javan_os_random_bytes(uuid->bytes, 16);
            uuid->bytes[6] = (unsigned char) ((uuid->bytes[6] & 0x0fU) | 0x40U);
            uuid->bytes[8] = (unsigned char) ((uuid->bytes[8] & 0x3fU) | 0x80U);
            javan_update_runtime_allocation_kind((void*) uuid, JAVAN_RUNTIME_KIND_UUID);
            return (void*) uuid;
        }

        void* javan_uuid_to_string(void* value) {
            if (value == NULL || ((javan_uuid_state*) value)->magic != JAVAN_UUID_MAGIC) {
                javan_panic("invalid UUID state");
            }
            static const char hex[] = "0123456789abcdef";
            void* uuid_root = value;
            void** roots[] = {(void**) &uuid_root};
            javan_root_frame_push(roots, 1);
            javan_uuid_state* uuid = (javan_uuid_state*) uuid_root;
            char* text = javan_string_alloc(37);
            int output = 0;
            for (int index = 0; index < 16; index++) {
                unsigned char byte = uuid->bytes[index];
                text[output++] = hex[byte >> 4];
                text[output++] = hex[byte & 0x0fU];
                if (index == 3 || index == 5 || index == 7 || index == 9) {
                    text[output++] = '-';
                }
            }
            text[output] = '\\0';
            javan_root_frame_pop(roots);
            return (void*) text;
        }

        """;
    private static final String SOURCE_BASE64 = """
        static unsigned char javan_base64_encoder_handle;
        static unsigned char javan_base64_decoder_handle;
        static const char javan_base64_alphabet[] =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";

        void* javan_base64_get_encoder(void) {
            return (void*) &javan_base64_encoder_handle;
        }

        void* javan_base64_get_decoder(void) {
            return (void*) &javan_base64_decoder_handle;
        }

        static void javan_base64_encoder_checked(void* value) {
            if (value != (void*) &javan_base64_encoder_handle) {
                javan_panic("invalid Base64 encoder");
            }
        }

        static void javan_base64_decoder_checked(void* value) {
            if (value != (void*) &javan_base64_decoder_handle) {
                javan_panic("invalid Base64 decoder");
            }
        }

        static int javan_base64_encoded_length(int input_length) {
            if (input_length < 0 || input_length > (INT_MAX / 4) * 3) {
                javan_panic("Base64 input is too large");
            }
            return ((input_length + 2) / 3) * 4;
        }

        static void javan_base64_encode_into(
            const unsigned char* input,
            int input_length,
            unsigned char* output
        ) {
            int input_index = 0;
            int output_index = 0;
            while (input_index + 3 <= input_length) {
                unsigned int bits = ((unsigned int) input[input_index] << 16)
                    | ((unsigned int) input[input_index + 1] << 8)
                    | (unsigned int) input[input_index + 2];
                output[output_index++] = (unsigned char) javan_base64_alphabet[(bits >> 18) & 0x3fU];
                output[output_index++] = (unsigned char) javan_base64_alphabet[(bits >> 12) & 0x3fU];
                output[output_index++] = (unsigned char) javan_base64_alphabet[(bits >> 6) & 0x3fU];
                output[output_index++] = (unsigned char) javan_base64_alphabet[bits & 0x3fU];
                input_index += 3;
            }
            int remaining = input_length - input_index;
            if (remaining == 1) {
                unsigned int bits = (unsigned int) input[input_index] << 16;
                output[output_index++] = (unsigned char) javan_base64_alphabet[(bits >> 18) & 0x3fU];
                output[output_index++] = (unsigned char) javan_base64_alphabet[(bits >> 12) & 0x3fU];
                output[output_index++] = '=';
                output[output_index] = '=';
            } else if (remaining == 2) {
                unsigned int bits = ((unsigned int) input[input_index] << 16)
                    | ((unsigned int) input[input_index + 1] << 8);
                output[output_index++] = (unsigned char) javan_base64_alphabet[(bits >> 18) & 0x3fU];
                output[output_index++] = (unsigned char) javan_base64_alphabet[(bits >> 12) & 0x3fU];
                output[output_index++] = (unsigned char) javan_base64_alphabet[(bits >> 6) & 0x3fU];
                output[output_index] = '=';
            }
        }

        void* javan_base64_encode_bytes(void* encoder, void* input) {
            javan_base64_encoder_checked(encoder);
            javan_byte_array* bytes = (javan_byte_array*) javan_array_checked(input);
            javan_array_kind_checked((javan_array_header*) bytes, JAVAN_ARRAY_KIND_BYTE);
            void* input_root = input;
            void** roots[] = {(void**) &input_root};
            javan_root_frame_push(roots, 1);
            int output_length = javan_base64_encoded_length(bytes->length);
            javan_byte_array* result = (javan_byte_array*) javan_byte_array_new(output_length);
            bytes = (javan_byte_array*) input_root;
            javan_base64_encode_into(
                (const unsigned char*) bytes->values,
                bytes->length,
                (unsigned char*) result->values
            );
            javan_root_frame_pop(roots);
            return (void*) result;
        }

        void* javan_base64_encode_string(void* encoder, void* input) {
            javan_base64_encoder_checked(encoder);
            javan_byte_array* bytes = (javan_byte_array*) javan_array_checked(input);
            javan_array_kind_checked((javan_array_header*) bytes, JAVAN_ARRAY_KIND_BYTE);
            void* input_root = input;
            void** roots[] = {(void**) &input_root};
            javan_root_frame_push(roots, 1);
            int output_length = javan_base64_encoded_length(bytes->length);
            char* result = javan_string_alloc((unsigned long) output_length + 1UL);
            bytes = (javan_byte_array*) input_root;
            javan_base64_encode_into(
                (const unsigned char*) bytes->values,
                bytes->length,
                (unsigned char*) result
            );
            result[output_length] = '\\0';
            javan_root_frame_pop(roots);
            return (void*) result;
        }

        static int javan_base64_value(unsigned char value) {
            if (value >= 'A' && value <= 'Z') {
                return (int) (value - 'A');
            }
            if (value >= 'a' && value <= 'z') {
                return (int) (value - 'a') + 26;
            }
            if (value >= '0' && value <= '9') {
                return (int) (value - '0') + 52;
            }
            if (value == '+') {
                return 62;
            }
            if (value == '/') {
                return 63;
            }
            return -1;
        }

        static int javan_base64_decode_status(const unsigned char* input, int input_length) {
            if (input == NULL || input_length < 0 || input_length % 4 == 1) {
                return 1;
            }
            int padding = 0;
            if (input_length > 0 && input[input_length - 1] == '=') {
                padding++;
                if (input_length > 1 && input[input_length - 2] == '=') {
                    padding++;
                }
            }
            if (padding > 0 && (input_length < 4 || input_length % 4 != 0)) {
                return 1;
            }
            int data_length = input_length - padding;
            if (data_length % 4 == 1) {
                return 1;
            }
            for (int index = 0; index < data_length; index++) {
                if (javan_base64_value(input[index]) < 0) {
                    return 1;
                }
            }
            for (int index = data_length; index < input_length; index++) {
                if (input[index] != '=') {
                    return 1;
                }
            }
            return 0;
        }

        int javan_base64_decode_bytes_status(void* decoder, void* input) {
            javan_base64_decoder_checked(decoder);
            javan_byte_array* bytes = (javan_byte_array*) javan_array_checked(input);
            javan_array_kind_checked((javan_array_header*) bytes, JAVAN_ARRAY_KIND_BYTE);
            return javan_base64_decode_status((const unsigned char*) bytes->values, bytes->length);
        }

        int javan_base64_decode_string_status(void* decoder, void* input) {
            javan_base64_decoder_checked(decoder);
            if (input == NULL) {
                javan_panic("null Base64 input");
            }
            unsigned long length = strlen((const char*) input);
            if (length > (unsigned long) INT_MAX) {
                return 1;
            }
            return javan_base64_decode_status((const unsigned char*) input, (int) length);
        }

        static int javan_base64_decoded_length(const unsigned char* input, int input_length) {
            int padding = input_length > 0 && input[input_length - 1] == '=' ? 1 : 0;
            padding += input_length > 1 && input[input_length - 2] == '=' ? 1 : 0;
            int data_length = input_length - padding;
            int remainder = data_length % 4;
            return (data_length / 4) * 3 + (remainder == 2 ? 1 : remainder == 3 ? 2 : 0);
        }

        static void javan_base64_decode_into(
            const unsigned char* input,
            int input_length,
            signed char* output
        ) {
            int padding = input_length > 0 && input[input_length - 1] == '=' ? 1 : 0;
            padding += input_length > 1 && input[input_length - 2] == '=' ? 1 : 0;
            int data_length = input_length - padding;
            int input_index = 0;
            int output_index = 0;
            while (input_index + 4 <= data_length) {
                unsigned int bits = ((unsigned int) javan_base64_value(input[input_index]) << 18)
                    | ((unsigned int) javan_base64_value(input[input_index + 1]) << 12)
                    | ((unsigned int) javan_base64_value(input[input_index + 2]) << 6)
                    | (unsigned int) javan_base64_value(input[input_index + 3]);
                output[output_index++] = (signed char) (bits >> 16);
                output[output_index++] = (signed char) (bits >> 8);
                output[output_index++] = (signed char) bits;
                input_index += 4;
            }
            int remaining = data_length - input_index;
            if (remaining == 2) {
                unsigned int bits = ((unsigned int) javan_base64_value(input[input_index]) << 18)
                    | ((unsigned int) javan_base64_value(input[input_index + 1]) << 12);
                output[output_index] = (signed char) (bits >> 16);
            } else if (remaining == 3) {
                unsigned int bits = ((unsigned int) javan_base64_value(input[input_index]) << 18)
                    | ((unsigned int) javan_base64_value(input[input_index + 1]) << 12)
                    | ((unsigned int) javan_base64_value(input[input_index + 2]) << 6);
                output[output_index++] = (signed char) (bits >> 16);
                output[output_index] = (signed char) (bits >> 8);
            }
        }

        void* javan_base64_decode_bytes(void* decoder, void* input) {
            javan_base64_decoder_checked(decoder);
            javan_byte_array* bytes = (javan_byte_array*) javan_array_checked(input);
            javan_array_kind_checked((javan_array_header*) bytes, JAVAN_ARRAY_KIND_BYTE);
            if (javan_base64_decode_status((const unsigned char*) bytes->values, bytes->length) != 0) {
                javan_panic("invalid Base64 input");
            }
            void* input_root = input;
            void** roots[] = {(void**) &input_root};
            javan_root_frame_push(roots, 1);
            int output_length = javan_base64_decoded_length(
                (const unsigned char*) bytes->values,
                bytes->length
            );
            javan_byte_array* result = (javan_byte_array*) javan_byte_array_new(output_length);
            bytes = (javan_byte_array*) input_root;
            javan_base64_decode_into(
                (const unsigned char*) bytes->values,
                bytes->length,
                result->values
            );
            javan_root_frame_pop(roots);
            return (void*) result;
        }

        void* javan_base64_decode_string(void* decoder, void* input) {
            javan_base64_decoder_checked(decoder);
            if (input == NULL) {
                javan_panic("null Base64 input");
            }
            unsigned long measured_length = strlen((const char*) input);
            if (measured_length > (unsigned long) INT_MAX
                || javan_base64_decode_status((const unsigned char*) input, (int) measured_length) != 0) {
                javan_panic("invalid Base64 input");
            }
            void* input_root = input;
            void** roots[] = {(void**) &input_root};
            javan_root_frame_push(roots, 1);
            int input_length = (int) measured_length;
            int output_length = javan_base64_decoded_length(
                (const unsigned char*) input_root,
                input_length
            );
            javan_byte_array* result = (javan_byte_array*) javan_byte_array_new(output_length);
            javan_base64_decode_into(
                (const unsigned char*) input_root,
                input_length,
                result->values
            );
            javan_root_frame_pop(roots);
            return (void*) result;
        }

        """;
    private static final String SOURCE_ARRAYS_TAIL = """
        static void javan_array_bounds_checked(javan_array_header* array, int index) {
            if (index < 0 || index >= array->length) {
                javan_panic("array index out of bounds");
            }
        }

        static void javan_array_range_checked(javan_array_header* array, int position, int length) {
            if (position < 0 || length < 0 || position > array->length || length > array->length - position) {
                javan_panic("array copy out of bounds");
            }
        }

        static void javan_array_kind_checked(javan_array_header* array, int expected_kind) {
            if (array->kind != expected_kind) {
                javan_panic("array copy type mismatch");
            }
        }

        static void* javan_array_values(javan_array_header* array) {
            return ((char*) array) + sizeof(javan_array_header);
        }

        void javan_system_exit(int status) {
            exit(status);
        }

        void* javan_object_array_get(void* array, int index) {
            javan_object_array* values = (javan_object_array*) javan_array_checked(array);
            javan_array_bounds_checked((javan_array_header*) values, index);
            return values->values[index];
        }

        static void javan_array_access_throw(const char* throwable_type) {
            JavanSourceContext* source = javan_source_context_top;
            javan_pending_throw(
                throwable_type,
                NULL,
                source == NULL ? NULL : source->class_name,
                source == NULL ? NULL : source->method,
                source == NULL ? NULL : source->file,
                source == NULL ? -1 : source->line,
                source == NULL ? -1 : source->bytecode_offset,
                source == NULL ? NULL : source->source_line
            );
        }

        void* javan_object_array_get_pending(void* array, int index) {
            if (array == NULL) {
                javan_array_access_throw("java/lang/NullPointerException");
                return NULL;
            }
            javan_object_array* values = (javan_object_array*) array;
            if (index < 0 || index >= values->length) {
                javan_array_access_throw("java/lang/ArrayIndexOutOfBoundsException");
                return NULL;
            }
            return values->values[index];
        }

        static int javan_array_descriptor_valid(const char* descriptor) {
            if (descriptor == NULL || descriptor[0] != '[') {
                return 0;
            }
            const char* component = descriptor;
            while (component[0] == '[') {
                component++;
            }
            if (component[0] != '\\0'
                && strchr("ZBSCIJFD", component[0]) != NULL
                && component[1] == '\\0') {
                return 1;
            }
            unsigned long length = (unsigned long) strlen(component);
            return component[0] == 'L' && length >= 3UL && component[length - 1UL] == ';' ? 1 : 0;
        }

        static int javan_array_store_target_modeled(void* class_value) {
            javan_runtime_class_state* state = javan_runtime_class_checked_unlocked(class_value);
            if (state->exact_type_id != 0) {
                return 1;
            }
            if (state->is_array == 0 || javan_array_descriptor_valid(state->binary_name) == 0) {
                return 0;
            }
            void* component = javan_runtime_class_component_type_from_binary_name(state->binary_name);
            return component != NULL ? javan_array_store_target_modeled(component) : 0;
        }

        static int javan_array_store_value_modeled(void* value) {
            if (value == NULL || javan_builtin_enum_type(value) != NULL
                || javan_application_enum_type_id(value) != 0
                || javan_runtime_class_registry_contains(value) != 0
                || javan_is_system_class_loader(value) != 0
                || javan_registered_type_id(value) != 0) {
                return 1;
            }
            javan_allocation_metadata snapshot;
            if (javan_find_allocation(value, &snapshot) != 0) {
                if (snapshot.kind == JAVAN_HEAP_KIND_ARRAY) {
                    return javan_array_descriptor_valid(snapshot.array_class_name);
                }
                if (javan_runtime_class_type_id_for_runtime_kind(snapshot.runtime_kind) != 0
                    || snapshot.runtime_kind == JAVAN_RUNTIME_KIND_PLAIN_OBJECT
                    || snapshot.runtime_kind == JAVAN_RUNTIME_KIND_STRING
                    || snapshot.runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_LIST
                    || snapshot.runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_MAP
                    || snapshot.runtime_kind == JAVAN_RUNTIME_KIND_CONSTRUCTOR
                    || snapshot.runtime_kind == JAVAN_RUNTIME_KIND_FIELD) {
                    return 1;
                }
                return 0;
            }
            return javan_probably_string_key(value);
        }

        static const char* javan_array_store_exact_type_name(void* value) {
            const char* enum_type = javan_builtin_enum_type(value);
            if (enum_type != NULL) {
                return enum_type;
            }
            int type_id = javan_registered_type_id_locked(value);
            javan_allocation_node* node = javan_find_allocation_locked(value, NULL);
            if (type_id == 0 && node != NULL) {
                type_id = javan_runtime_class_type_id_for_runtime_kind(node->runtime_kind);
            }
            if (type_id > 0) {
                JavanTypeDescriptor* descriptor = javan_type_descriptor_for(type_id);
                if (descriptor != NULL) {
                    return descriptor->name;
                }
            }
            const unsigned long platform_count = sizeof(javan_platform_class_entries)
                / sizeof(javan_platform_class_entries[0]);
            for (unsigned long index = 0; index < platform_count; index++) {
                if (type_id == javan_platform_class_entries[index].type_id) {
                    return javan_platform_class_entries[index].binary_name;
                }
            }
            if (node != NULL && node->runtime_kind == JAVAN_RUNTIME_KIND_STRING) {
                return "java.lang.String";
            }
            if (node == NULL && type_id == 0 && javan_probably_string_key(value) != 0) {
                return "java.lang.String";
            }
            return NULL;
        }

        static int javan_array_store_exact_type_match(const char* array_type, void* value) {
            if (array_type == NULL || array_type[0] != '[' || array_type[1] != 'L') {
                return 0;
            }
            const char* value_type = javan_array_store_exact_type_name(value);
            if (value_type == NULL) {
                return 0;
            }
            unsigned long value_length = (unsigned long) strlen(value_type);
            unsigned long array_length = (unsigned long) strlen(array_type);
            return array_length == value_length + 3UL
                && memcmp(array_type + 2, value_type, value_length) == 0;
        }

        static int javan_array_store_fast_compatible(const char* array_type, void* value) {
            return value == NULL || array_type == NULL
                || strcmp(array_type, "[Ljava.lang.Object;") == 0
                || javan_array_descriptor_valid(array_type) == 0
                || (array_type[1] != 'L' && array_type[1] != '[')
                || javan_array_store_exact_type_match(array_type, value) != 0;
        }

        static int javan_array_store_component_accepts(
            void* component_class,
            int* target_modeled,
            void* value
        ) {
            if (component_class == NULL || javan_class_is_instance(component_class, value) != 0) {
                return 1;
            }
            if (*target_modeled < 0) {
                *target_modeled = javan_array_store_target_modeled(component_class);
            }
            return *target_modeled == 0 || javan_array_store_value_modeled(value) == 0;
        }

        static void javan_array_move(
            javan_array_header* source,
            int source_position,
            javan_array_header* target,
            int target_position,
            int length
        ) {
            memmove(
                ((char*) javan_array_values(target))
                    + ((unsigned long) target_position * (unsigned long) target->element_size),
                ((char*) javan_array_values(source))
                    + ((unsigned long) source_position * (unsigned long) source->element_size),
                (unsigned long) length * (unsigned long) source->element_size
            );
        }

        void javan_system_arraycopy(void* source, int source_position, void* target, int target_position, int length) {
            void* source_root = source;
            void* target_root = target;
            void* component_root = NULL;
            void** roots[] = {
                (void**) &source_root,
                (void**) &target_root,
                (void**) &component_root
            };
            javan_runtime_lock_enter();
            if (target_root == NULL || source_root == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            javan_allocation_node* target_node = javan_find_allocation_locked(target_root, NULL);
            javan_allocation_node* source_node = javan_find_allocation_locked(source_root, NULL);
            if (target_node == NULL || target_node->kind != JAVAN_HEAP_KIND_ARRAY
                || source_node == NULL || source_node->kind != JAVAN_HEAP_KIND_ARRAY) {
                javan_pending_throw("java/lang/ArrayStoreException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            javan_array_header* source_array = (javan_array_header*) source_root;
            javan_array_header* target_array = (javan_array_header*) target_root;
            if (source_array->kind != target_array->kind
                || source_array->element_size != target_array->element_size) {
                javan_pending_throw("java/lang/ArrayStoreException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            if (source_position < 0 || target_position < 0 || length < 0
                || source_position > source_array->length || length > source_array->length - source_position
                || target_position > target_array->length || length > target_array->length - target_position) {
                javan_pending_throw("java/lang/ArrayIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            if (length == 0) {
                javan_runtime_lock_leave();
                return;
            }
            const char* source_class_name = source_array->class_name;
            const char* target_class_name = target_array->class_name;
            if (source_array->kind != JAVAN_ARRAY_KIND_OBJECT
                || source_class_name == NULL || target_class_name == NULL
                || strcmp(target_class_name, "[Ljava.lang.Object;") == 0
                || strcmp(source_class_name, target_class_name) == 0
                || javan_array_descriptor_valid(target_class_name) == 0
                || (target_class_name[1] != 'L' && target_class_name[1] != '[')) {
                javan_array_move(source_array, source_position, target_array, target_position, length);
                javan_runtime_lock_leave();
                return;
            }
            int target_modeled = -1;
            int roots_pushed = 0;
            javan_object_array* source_values = (javan_object_array*) source_root;
            javan_object_array* target_values = (javan_object_array*) target_root;
            for (int index = 0; index < length; index++) {
                void* value = source_values->values[source_position + index];
                if (value == NULL || javan_array_store_exact_type_match(target_class_name, value) != 0) {
                    target_values->values[target_position + index] = value;
                    continue;
                }
                if (roots_pushed == 0) {
                    javan_root_frame_push(roots, 3);
                    roots_pushed = 1;
                    component_root = javan_runtime_class_component_type_from_binary_name(target_class_name);
                }
                if (javan_array_store_component_accepts(
                        component_root,
                        &target_modeled,
                        value
                    ) == 0) {
                    javan_pending_throw("java/lang/ArrayStoreException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    javan_root_frame_pop(roots);
                    javan_runtime_lock_leave();
                    return;
                }
                if (target_modeled == 0) {
                    javan_array_move(
                        source_array,
                        source_position + index,
                        target_array,
                        target_position + index,
                        length - index
                    );
                    javan_root_frame_pop(roots);
                    javan_runtime_lock_leave();
                    return;
                }
                target_values->values[target_position + index] = value;
            }
            if (roots_pushed != 0) {
                javan_root_frame_pop(roots);
            }
            javan_runtime_lock_leave();
        }

        void javan_object_array_set(void* array, int index, void* value) {
            void* array_root = array;
            void* value_root = value;
            void* component_root = NULL;
            void** roots[] = {
                (void**) &array_root,
                (void**) &value_root,
                (void**) &component_root
            };
            javan_runtime_lock_enter();
            if (array_root == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            javan_object_array* values = (javan_object_array*) array_root;
            if (index < 0 || index >= values->length) {
                javan_pending_throw("java/lang/ArrayIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            const char* class_name = values->class_name;
            if (javan_array_store_fast_compatible(class_name, value_root) == 0) {
                javan_root_frame_push(roots, 3);
                component_root = javan_runtime_class_component_type_from_binary_name(class_name);
                int target_modeled = -1;
                if (javan_array_store_component_accepts(
                    component_root,
                    &target_modeled,
                    value_root
                ) == 0) {
                    javan_pending_throw("java/lang/ArrayStoreException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    javan_root_frame_pop(roots);
                    javan_runtime_lock_leave();
                    return;
                }
                javan_root_frame_pop(roots);
            }
            values->values[index] = value_root;
            javan_runtime_lock_leave();
        }

        int javan_int_array_get(void* array, int index) {
            javan_int_array* values = (javan_int_array*) javan_array_checked(array);
            javan_array_bounds_checked((javan_array_header*) values, index);
            return values->values[index];
        }

        int javan_int_array_get_pending(void* array, int index) {
            if (array == NULL) {
                javan_array_access_throw("java/lang/NullPointerException");
                return 0;
            }
            javan_int_array* values = (javan_int_array*) array;
            if (index < 0 || index >= values->length) {
                javan_array_access_throw("java/lang/ArrayIndexOutOfBoundsException");
                return 0;
            }
            return values->values[index];
        }

        void javan_int_array_set(void* array, int index, int value) {
            javan_int_array* values = (javan_int_array*) javan_array_checked(array);
            javan_array_bounds_checked((javan_array_header*) values, index);
            values->values[index] = value;
        }

        void javan_int_array_set_pending(void* array, int index, int value) {
            if (array == NULL) {
                javan_array_access_throw("java/lang/NullPointerException");
                return;
            }
            javan_int_array* values = (javan_int_array*) array;
            if (index < 0 || index >= values->length) {
                javan_array_access_throw("java/lang/ArrayIndexOutOfBoundsException");
                return;
            }
            values->values[index] = value;
        }

        long long javan_long_array_get(void* array, int index) {
            javan_long_array* values = (javan_long_array*) javan_array_checked(array);
            javan_array_bounds_checked((javan_array_header*) values, index);
            return values->values[index];
        }

        long long javan_long_array_get_pending(void* array, int index) {
            if (array == NULL) {
                javan_array_access_throw("java/lang/NullPointerException");
                return 0LL;
            }
            javan_long_array* values = (javan_long_array*) array;
            if (index < 0 || index >= values->length) {
                javan_array_access_throw("java/lang/ArrayIndexOutOfBoundsException");
                return 0LL;
            }
            return values->values[index];
        }

        void javan_long_array_set(void* array, int index, long long value) {
            javan_long_array* values = (javan_long_array*) javan_array_checked(array);
            javan_array_bounds_checked((javan_array_header*) values, index);
            values->values[index] = value;
        }

        void javan_long_array_set_pending(void* array, int index, long long value) {
            if (array == NULL) {
                javan_array_access_throw("java/lang/NullPointerException");
                return;
            }
            javan_long_array* values = (javan_long_array*) array;
            if (index < 0 || index >= values->length) {
                javan_array_access_throw("java/lang/ArrayIndexOutOfBoundsException");
                return;
            }
            values->values[index] = value;
        }

        float javan_float_array_get(void* array, int index) {
            javan_float_array* values = (javan_float_array*) javan_array_checked(array);
            javan_array_bounds_checked((javan_array_header*) values, index);
            return values->values[index];
        }

        float javan_float_array_get_pending(void* array, int index) {
            if (array == NULL) {
                javan_array_access_throw("java/lang/NullPointerException");
                return 0.0F;
            }
            javan_float_array* values = (javan_float_array*) array;
            if (index < 0 || index >= values->length) {
                javan_array_access_throw("java/lang/ArrayIndexOutOfBoundsException");
                return 0.0F;
            }
            return values->values[index];
        }

        void javan_float_array_set(void* array, int index, float value) {
            javan_float_array* values = (javan_float_array*) javan_array_checked(array);
            javan_array_bounds_checked((javan_array_header*) values, index);
            values->values[index] = value;
        }

        void javan_float_array_set_pending(void* array, int index, float value) {
            if (array == NULL) {
                javan_array_access_throw("java/lang/NullPointerException");
                return;
            }
            javan_float_array* values = (javan_float_array*) array;
            if (index < 0 || index >= values->length) {
                javan_array_access_throw("java/lang/ArrayIndexOutOfBoundsException");
                return;
            }
            values->values[index] = value;
        }

        double javan_double_array_get(void* array, int index) {
            javan_double_array* values = (javan_double_array*) javan_array_checked(array);
            javan_array_bounds_checked((javan_array_header*) values, index);
            return values->values[index];
        }

        double javan_double_array_get_pending(void* array, int index) {
            if (array == NULL) {
                javan_array_access_throw("java/lang/NullPointerException");
                return 0.0;
            }
            javan_double_array* values = (javan_double_array*) array;
            if (index < 0 || index >= values->length) {
                javan_array_access_throw("java/lang/ArrayIndexOutOfBoundsException");
                return 0.0;
            }
            return values->values[index];
        }

        void javan_double_array_set(void* array, int index, double value) {
            javan_double_array* values = (javan_double_array*) javan_array_checked(array);
            javan_array_bounds_checked((javan_array_header*) values, index);
            values->values[index] = value;
        }

        void javan_double_array_set_pending(void* array, int index, double value) {
            if (array == NULL) {
                javan_array_access_throw("java/lang/NullPointerException");
                return;
            }
            javan_double_array* values = (javan_double_array*) array;
            if (index < 0 || index >= values->length) {
                javan_array_access_throw("java/lang/ArrayIndexOutOfBoundsException");
                return;
            }
            values->values[index] = value;
        }

        int javan_byte_array_get(void* array, int index) {
            javan_byte_array* values = (javan_byte_array*) javan_array_checked(array);
            javan_array_bounds_checked((javan_array_header*) values, index);
            return values->values[index];
        }

        int javan_byte_array_get_pending(void* array, int index) {
            if (array == NULL) {
                javan_array_access_throw("java/lang/NullPointerException");
                return 0;
            }
            javan_byte_array* values = (javan_byte_array*) array;
            if (index < 0 || index >= values->length) {
                javan_array_access_throw("java/lang/ArrayIndexOutOfBoundsException");
                return 0;
            }
            return values->kind == JAVAN_ARRAY_KIND_BOOLEAN
                ? values->values[index] != 0
                : values->values[index];
        }

        void javan_byte_array_set(void* array, int index, int value) {
            javan_byte_array* values = (javan_byte_array*) javan_array_checked(array);
            javan_array_bounds_checked((javan_array_header*) values, index);
            values->values[index] = (signed char) value;
        }

        void javan_byte_array_set_pending(void* array, int index, int value) {
            if (array == NULL) {
                javan_array_access_throw("java/lang/NullPointerException");
                return;
            }
            javan_byte_array* values = (javan_byte_array*) array;
            if (index < 0 || index >= values->length) {
                javan_array_access_throw("java/lang/ArrayIndexOutOfBoundsException");
                return;
            }
            values->values[index] = values->kind == JAVAN_ARRAY_KIND_BOOLEAN
                ? (signed char) (value & 1)
                : (signed char) value;
        }

        void* javan_byte_array_from(const signed char* data, int length) {
            if (length < 0) {
                javan_panic("negative byte array length");
            }
            if (data == NULL && length > 0) {
                javan_panic("null byte array input");
            }
            javan_byte_array* result = (javan_byte_array*) javan_byte_array_new(length);
            if (length > 0) {
                memcpy(result->values, data, (unsigned long) length);
            }
            return result;
        }

        static int javan_wtf8_sequence_width(const unsigned char* value, int remaining) {
            if (remaining <= 0) {
                return 0;
            }
            unsigned int first = value[0];
            if (first <= 0x7FU) {
                return 1;
            }
            if (first == 0xC0U && remaining >= 2 && value[1] == 0x80U) {
                return -2;
            }
            if (first >= 0xC2U && first <= 0xDFU) {
                return remaining >= 2 && (value[1] & 0xC0U) == 0x80U ? 2 : 0;
            }
            if (first >= 0xE0U && first <= 0xEFU) {
                if (remaining < 3
                    || (value[1] & 0xC0U) != 0x80U
                    || (value[2] & 0xC0U) != 0x80U
                    || (first == 0xE0U && value[1] < 0xA0U)) {
                    return 0;
                }
                if (first == 0xEDU && value[1] >= 0xA0U) {
                    return -3;
                }
                return 3;
            }
            if (first >= 0xF0U && first <= 0xF4U) {
                if (remaining < 4
                    || (value[1] & 0xC0U) != 0x80U
                    || (value[2] & 0xC0U) != 0x80U
                    || (value[3] & 0xC0U) != 0x80U
                    || (first == 0xF0U && value[1] < 0x90U)
                    || (first == 0xF4U && value[1] > 0x8FU)) {
                    return 0;
                }
                return 4;
            }
            return 0;
        }

        static int javan_utf8_encoded_length_from_wtf8(const unsigned char* value, int length) {
            int input_index = 0;
            int output_length = 0;
            while (input_index < length) {
                int width = javan_wtf8_sequence_width(value + input_index, length - input_index);
                if (width == 0) {
                    javan_panic("invalid UTF-8 string");
                }
                if (width == -2) {
                    input_index += 2;
                    output_length++;
                } else if (width == -3
                    && value[input_index] == 0xEDU
                    && value[input_index + 1] >= 0xA0U && value[input_index + 1] <= 0xAFU
                    && input_index + 6 <= length
                    && value[input_index + 3] == 0xEDU
                    && value[input_index + 4] >= 0xB0U && value[input_index + 4] <= 0xBFU
                    && (value[input_index + 5] & 0xC0U) == 0x80U) {
                    input_index += 6;
                    output_length += 4;
                } else if (width < 0) {
                    input_index -= width;
                    output_length++;
                } else {
                    input_index += width;
                    output_length += width;
                }
            }
            return output_length;
        }

        static void javan_string_from_utf8_bytes_into(void** result, const char* value, int length) {
            if (result == NULL || value == NULL || length < 0) {
                javan_panic("invalid UTF-8 string input");
            }
            const unsigned char* input = (const unsigned char*) value;
            int input_index = 0;
            int output_length = 0;
            while (input_index < length) {
                if (input[input_index] == 0U) {
                    if (output_length > INT_MAX - 2) {
                        javan_panic("string length overflow");
                    }
                    output_length += 2;
                    input_index++;
                    continue;
                }
                int width = javan_wtf8_sequence_width(input + input_index, length - input_index);
                if (width <= 0 || output_length > INT_MAX - width) {
                    javan_panic("invalid UTF-8 string");
                }
                output_length += width;
                input_index += width;
            }
            void* source_root = (void*) value;
            void** javan_string_utf8_bytes_roots[] = {
                (void**) &source_root,
                result
            };
            javan_root_frame_push(javan_string_utf8_bytes_roots, 2);
            char* output = (char*) javan_alloc_runtime_rooted(
                (unsigned long) output_length + 1UL, result, JAVAN_RUNTIME_KIND_STRING
            );
            input = (const unsigned char*) source_root;
            input_index = 0;
            while (input_index < length) {
                if (input[input_index] == 0U) {
                    *output++ = (char) 0xC0U;
                    *output++ = (char) 0x80U;
                    input_index++;
                    continue;
                }
                int width = javan_wtf8_sequence_width(input + input_index, length - input_index);
                memcpy(output, input + input_index, (unsigned long) width);
                output += width;
                input_index += width;
            }
            *output = '\\0';
            javan_root_frame_pop(javan_string_utf8_bytes_roots);
        }

        static void* javan_string_from_utf8_bytes(const char* value, int length) {
            void* result = NULL;
            void** roots[] = {&result};
            javan_root_frame_push(roots, 1);
            javan_string_from_utf8_bytes_into(&result, value, length);
            javan_root_frame_pop(roots);
            return result;
        }

        void* javan_string_get_bytes_charset(const char* value, void* charset) {
            if (value == NULL) {
                javan_panic("null string");
            }
            (void) javan_charset_utf8_checked(charset);
            unsigned long measured_length = strlen(value);
            if (measured_length > (unsigned long) INT_MAX) {
                javan_panic("string is too large");
            }
            const unsigned char* input = (const unsigned char*) value;
            int input_length = (int) measured_length;
            int output_length = javan_utf8_encoded_length_from_wtf8(input, input_length);
            javan_byte_array* result = (javan_byte_array*) javan_byte_array_new(output_length);
            int input_index = 0;
            int output_index = 0;
            while (input_index < input_length) {
                int width = javan_wtf8_sequence_width(input + input_index, input_length - input_index);
                if (width == -2) {
                    result->values[output_index++] = 0;
                    input_index += 2;
                } else if (width == -3
                    && input[input_index] == 0xEDU
                    && input[input_index + 1] >= 0xA0U && input[input_index + 1] <= 0xAFU
                    && input_index + 6 <= input_length
                    && input[input_index + 3] == 0xEDU
                    && input[input_index + 4] >= 0xB0U && input[input_index + 4] <= 0xBFU
                    && (input[input_index + 5] & 0xC0U) == 0x80U) {
                    unsigned int high = ((unsigned int) (input[input_index] & 0x0FU) << 12)
                        | ((unsigned int) (input[input_index + 1] & 0x3FU) << 6)
                        | (unsigned int) (input[input_index + 2] & 0x3FU);
                    unsigned int low = ((unsigned int) (input[input_index + 3] & 0x0FU) << 12)
                        | ((unsigned int) (input[input_index + 4] & 0x3FU) << 6)
                        | (unsigned int) (input[input_index + 5] & 0x3FU);
                    unsigned int code_point = 0x10000U + ((high - 0xD800U) << 10) + (low - 0xDC00U);
                    result->values[output_index++] = (signed char) (0xF0U | (code_point >> 18));
                    result->values[output_index++] = (signed char) (0x80U | ((code_point >> 12) & 0x3FU));
                    result->values[output_index++] = (signed char) (0x80U | ((code_point >> 6) & 0x3FU));
                    result->values[output_index++] = (signed char) (0x80U | (code_point & 0x3FU));
                    input_index += 6;
                } else if (width < 0) {
                    result->values[output_index++] = 63;
                    input_index -= width;
                } else {
                    memcpy(result->values + output_index, input + input_index, (unsigned long) width);
                    input_index += width;
                    output_index += width;
                }
            }
            return result;
        }

        JavanByteArray javan_byte_array_export(void* array) {
            javan_byte_array* values = (javan_byte_array*) javan_array_checked(array);
            JavanByteArray result;
            result.length = values->length;
            result.data = NULL;
            if (values->length > 0) {
                void* array_root = array;
                void** javan_byte_export_roots[] = {
                    (void**) &array_root
                };
                javan_root_frame_push(javan_byte_export_roots, 1);
                values = (javan_byte_array*) javan_array_checked(array_root);
                result.data = (signed char*) javan_export_alloc((unsigned long) values->length);
                memcpy(result.data, values->values, (unsigned long) values->length);
                javan_root_frame_pop(javan_byte_export_roots);
            }
            return result;
        }

        JavanNativeImportedByteArray javan_native_import_byte_array(void* array) {
            if (array == NULL) {
                javan_panic("native import byte[] argument is null");
            }
            JavanNativeImportedByteArray result;
            int valid = 0;
            javan_runtime_lock_enter();
            javan_allocation_node* node = javan_find_allocation_locked(array, NULL);
            if (node != NULL && node->kind == JAVAN_HEAP_KIND_ARRAY && node->type_id == JAVAN_ARRAY_KIND_BYTE) {
                javan_byte_array* values = (javan_byte_array*) array;
                result.data = values->values;
                result.length = values->length;
                valid = 1;
            }
            javan_runtime_lock_leave();
            if (valid == 0) {
                javan_panic("native import argument is not byte[]");
            }
            return result;
        }

        int javan_short_array_get(void* array, int index) {
            javan_short_array* values = (javan_short_array*) javan_array_checked(array);
            javan_array_bounds_checked((javan_array_header*) values, index);
            return values->values[index];
        }

        int javan_short_array_get_pending(void* array, int index) {
            if (array == NULL) {
                javan_array_access_throw("java/lang/NullPointerException");
                return 0;
            }
            javan_short_array* values = (javan_short_array*) array;
            if (index < 0 || index >= values->length) {
                javan_array_access_throw("java/lang/ArrayIndexOutOfBoundsException");
                return 0;
            }
            return values->values[index];
        }

        void javan_short_array_set(void* array, int index, int value) {
            javan_short_array* values = (javan_short_array*) javan_array_checked(array);
            javan_array_bounds_checked((javan_array_header*) values, index);
            values->values[index] = (short) value;
        }

        void javan_short_array_set_pending(void* array, int index, int value) {
            if (array == NULL) {
                javan_array_access_throw("java/lang/NullPointerException");
                return;
            }
            javan_short_array* values = (javan_short_array*) array;
            if (index < 0 || index >= values->length) {
                javan_array_access_throw("java/lang/ArrayIndexOutOfBoundsException");
                return;
            }
            values->values[index] = (short) value;
        }

        int javan_char_array_get(void* array, int index) {
            javan_char_array* values = (javan_char_array*) javan_array_checked(array);
            javan_array_bounds_checked((javan_array_header*) values, index);
            return values->values[index];
        }

        int javan_char_array_get_pending(void* array, int index) {
            if (array == NULL) {
                javan_array_access_throw("java/lang/NullPointerException");
                return 0;
            }
            javan_char_array* values = (javan_char_array*) array;
            if (index < 0 || index >= values->length) {
                javan_array_access_throw("java/lang/ArrayIndexOutOfBoundsException");
                return 0;
            }
            return values->values[index];
        }

        void javan_char_array_set(void* array, int index, int value) {
            javan_char_array* values = (javan_char_array*) javan_array_checked(array);
            javan_array_bounds_checked((javan_array_header*) values, index);
            values->values[index] = (unsigned short) value;
        }

        void javan_char_array_set_pending(void* array, int index, int value) {
            if (array == NULL) {
                javan_array_access_throw("java/lang/NullPointerException");
                return;
            }
            javan_char_array* values = (javan_char_array*) array;
            if (index < 0 || index >= values->length) {
                javan_array_access_throw("java/lang/ArrayIndexOutOfBoundsException");
                return;
            }
            values->values[index] = (unsigned short) value;
        }

        int javan_array_length(void* array) {
            return javan_array_checked(array)->length;
        }

        static void javan_arrays_copy_of_into(
            void** result,
            void* array,
            int new_length,
            int expected_kind,
            void* (*allocate)(int)
        ) {
            if (result == NULL) {
                javan_panic("invalid array copy result");
            }
            javan_runtime_lock_enter();
            *result = NULL;
            javan_runtime_lock_leave();
            void* source_root = array;
            void** javan_array_copy_roots[] = {
                (void**) &source_root,
                result
            };
            javan_root_frame_push(javan_array_copy_roots, 2);
            javan_runtime_lock_enter();
            javan_array_header* source = javan_array_checked(source_root);
            javan_array_kind_checked(source, expected_kind);
            *result = allocate(new_length);
            source = javan_array_checked(source_root);
            javan_array_header* target = javan_array_checked(*result);
            int copied = source->length < new_length ? source->length : new_length;
            if (copied > 0) {
                memcpy(
                    javan_array_values(target),
                    javan_array_values(source),
                    (unsigned long) copied * (unsigned long) source->element_size
                );
            }
            javan_runtime_lock_leave();
            javan_root_frame_pop(javan_array_copy_roots);
        }

        void javan_arrays_copy_of_object_into(void** result, void* array, int new_length) {
            if (result == NULL) {
                javan_panic("invalid array copy result");
            }
            javan_runtime_lock_enter();
            *result = NULL;
            javan_runtime_lock_leave();
            void* source_root = array;
            void** javan_array_copy_roots[] = {
                (void**) &source_root,
                result
            };
            javan_root_frame_push(javan_array_copy_roots, 2);
            javan_runtime_lock_enter();
            javan_array_header* source = javan_array_checked(source_root);
            javan_array_kind_checked(source, JAVAN_ARRAY_KIND_OBJECT);
            *result = javan_object_array_new(new_length, source->class_name);
            source = javan_array_checked(source_root);
            javan_array_header* target = javan_array_checked(*result);
            int copied = source->length < new_length ? source->length : new_length;
            if (copied > 0) {
                memcpy(
                    javan_array_values(target),
                    javan_array_values(source),
                    (unsigned long) copied * (unsigned long) source->element_size
                );
            }
            javan_runtime_lock_leave();
            javan_root_frame_pop(javan_array_copy_roots);
        }

        void javan_arrays_copy_of_boolean_into(void** result, void* array, int new_length) {
            javan_arrays_copy_of_into(result, array, new_length, JAVAN_ARRAY_KIND_BOOLEAN, javan_boolean_array_new);
        }

        void javan_arrays_copy_of_int_into(void** result, void* array, int new_length) {
            javan_arrays_copy_of_into(result, array, new_length, JAVAN_ARRAY_KIND_INT, javan_int_array_new);
        }

        void javan_arrays_copy_of_long_into(void** result, void* array, int new_length) {
            javan_arrays_copy_of_into(result, array, new_length, JAVAN_ARRAY_KIND_LONG, javan_long_array_new);
        }

        void javan_arrays_copy_of_float_into(void** result, void* array, int new_length) {
            javan_arrays_copy_of_into(result, array, new_length, JAVAN_ARRAY_KIND_FLOAT, javan_float_array_new);
        }

        void javan_arrays_copy_of_double_into(void** result, void* array, int new_length) {
            javan_arrays_copy_of_into(result, array, new_length, JAVAN_ARRAY_KIND_DOUBLE, javan_double_array_new);
        }

        void javan_arrays_copy_of_byte_into(void** result, void* array, int new_length) {
            javan_arrays_copy_of_into(result, array, new_length, JAVAN_ARRAY_KIND_BYTE, javan_byte_array_new);
        }

        void javan_arrays_copy_of_short_into(void** result, void* array, int new_length) {
            javan_arrays_copy_of_into(result, array, new_length, JAVAN_ARRAY_KIND_SHORT, javan_short_array_new);
        }

        void javan_arrays_copy_of_char_into(void** result, void* array, int new_length) {
            javan_arrays_copy_of_into(result, array, new_length, JAVAN_ARRAY_KIND_CHAR, javan_char_array_new);
        }

        void* javan_arrays_copy_of_object(void* array, int new_length) {
            void* result = NULL;
            javan_arrays_copy_of_object_into(&result, array, new_length);
            return result;
        }

        void* javan_arrays_copy_of_boolean(void* array, int new_length) {
            void* result = NULL;
            javan_arrays_copy_of_boolean_into(&result, array, new_length);
            return result;
        }

        void* javan_arrays_copy_of_int(void* array, int new_length) {
            void* result = NULL;
            javan_arrays_copy_of_int_into(&result, array, new_length);
            return result;
        }

        void* javan_arrays_copy_of_long(void* array, int new_length) {
            void* result = NULL;
            javan_arrays_copy_of_long_into(&result, array, new_length);
            return result;
        }

        void* javan_arrays_copy_of_float(void* array, int new_length) {
            void* result = NULL;
            javan_arrays_copy_of_float_into(&result, array, new_length);
            return result;
        }

        void* javan_arrays_copy_of_double(void* array, int new_length) {
            void* result = NULL;
            javan_arrays_copy_of_double_into(&result, array, new_length);
            return result;
        }

        void* javan_arrays_copy_of_byte(void* array, int new_length) {
            void* result = NULL;
            javan_arrays_copy_of_byte_into(&result, array, new_length);
            return result;
        }

        void* javan_arrays_copy_of_short(void* array, int new_length) {
            void* result = NULL;
            javan_arrays_copy_of_short_into(&result, array, new_length);
            return result;
        }

        void* javan_arrays_copy_of_char(void* array, int new_length) {
            void* result = NULL;
            javan_arrays_copy_of_char_into(&result, array, new_length);
            return result;
        }

        void* javan_arrays_copy_of_range_byte(void* array, int begin, int end) {
            void* source_root = array;
            javan_array_header* source = javan_array_checked(source_root);
            javan_array_kind_checked(source, JAVAN_ARRAY_KIND_BYTE);
            if (begin > end) {
                javan_panic("array range invalid");
            }
            if (begin < 0 || begin > source->length) {
                javan_panic("array copy out of bounds");
            }
            int new_length = end - begin;
            void** javan_array_range_copy_roots[] = {
                (void**) &source_root
            };
            javan_root_frame_push(javan_array_range_copy_roots, 1);
            void* result = javan_byte_array_new(new_length);
            source = javan_array_checked(source_root);
            javan_array_header* target = javan_array_checked(result);
            int remaining = source->length - begin;
            int copied = remaining < new_length ? remaining : new_length;
            if (copied > 0) {
                memcpy(
                    javan_array_values(target),
                    ((char*) javan_array_values(source)) + ((unsigned long) begin * (unsigned long) source->element_size),
                    (unsigned long) copied * (unsigned long) source->element_size
                );
            }
            javan_root_frame_pop(javan_array_range_copy_roots);
            return result;
        }

        void* javan_arrays_copy_of_range_object(void* array, int begin, int end) {
            void* source_root = array;
            javan_array_header* source = javan_array_checked(source_root);
            javan_array_kind_checked(source, JAVAN_ARRAY_KIND_OBJECT);
            if (begin > end) {
                javan_panic("array range invalid");
            }
            if (begin < 0 || begin > source->length) {
                javan_panic("array copy out of bounds");
            }
            int new_length = end - begin;
            void** javan_array_range_copy_roots[] = {
                (void**) &source_root
            };
            javan_root_frame_push(javan_array_range_copy_roots, 1);
            void* result = javan_object_array_new(new_length, source->class_name);
            source = javan_array_checked(source_root);
            javan_array_header* target = javan_array_checked(result);
            int remaining = source->length - begin;
            int copied = remaining < new_length ? remaining : new_length;
            if (copied > 0) {
                memcpy(
                    javan_array_values(target),
                    ((char*) javan_array_values(source)) + ((unsigned long) begin * (unsigned long) source->element_size),
                    (unsigned long) copied * (unsigned long) source->element_size
                );
            }
            javan_root_frame_pop(javan_array_range_copy_roots);
            return result;
        }

        int javan_arrays_equals_byte(void* left, void* right) {
            if (left == NULL || right == NULL) {
                return left == right;
            }
            javan_byte_array* left_values = (javan_byte_array*) javan_array_checked(left);
            javan_byte_array* right_values = (javan_byte_array*) javan_array_checked(right);
            javan_array_kind_checked((javan_array_header*) left_values, JAVAN_ARRAY_KIND_BYTE);
            javan_array_kind_checked((javan_array_header*) right_values, JAVAN_ARRAY_KIND_BYTE);
            if (left == right) {
                return 1;
            }
            if (left_values->length != right_values->length) {
                return 0;
            }
            if (left_values->length == 0) {
                return 1;
            }
            return memcmp(
                left_values->values,
                right_values->values,
                (unsigned long) left_values->length
            ) == 0;
        }

        int javan_arrays_fill_byte(void* array, int value) {
            if (array == NULL) {
                return 1;
            }
            javan_byte_array* values = (javan_byte_array*) javan_array_checked(array);
            javan_array_kind_checked((javan_array_header*) values, JAVAN_ARRAY_KIND_BYTE);
            if (values->length > 0) {
                memset(values->values, (unsigned char) value, (unsigned long) values->length);
            }
            return 0;
        }

        int javan_arrays_fill_range_byte(void* array, int begin, int end, int value) {
            if (array == NULL) {
                return 1;
            }
            javan_byte_array* values = (javan_byte_array*) javan_array_checked(array);
            javan_array_kind_checked((javan_array_header*) values, JAVAN_ARRAY_KIND_BYTE);
            if (begin > end) {
                return 2;
            }
            if (begin < 0 || end > values->length) {
                return 3;
            }
            if (begin < end) {
                memset(values->values + begin, (unsigned char) value, (unsigned long) (end - begin));
            }
            return 0;
        }

        void* javan_string_array_from_args(int argc, char** argv) {
            int length = argc > 0 ? argc - 1 : 0;
            void* result = javan_object_array_new(length, "[Ljava.lang.String;");
            void* value = NULL;
            void** roots[] = {
                (void**) &result,
                (void**) &value
            };
            javan_root_frame_push(roots, 2);
            for (int index = 0; index < length; index++) {
                value = javan_string_from(argv[index + 1]);
                javan_object_array_set(result, index, value);
            }
            javan_root_frame_pop(roots);
            return result;
        }

        static int javan_modified_utf8_char_length(int value) {
            unsigned int ch = (unsigned int) value & 0xFFFFU;
            if (ch == 0U) {
                return 2;
            }
            if (ch <= 0x7FU) {
                return 1;
            }
            if (ch <= 0x7FFU) {
                return 2;
            }
            return 3;
        }

        static char* javan_modified_utf8_write_char(char* out, int value) {
            unsigned int ch = (unsigned int) value & 0xFFFFU;
            if (ch == 0U) {
                *out++ = (char) 0xC0U;
                *out++ = (char) 0x80U;
            } else if (ch <= 0x7FU) {
                *out++ = (char) ch;
            } else if (ch <= 0x7FFU) {
                *out++ = (char) (0xC0U | (ch >> 6));
                *out++ = (char) (0x80U | (ch & 0x3FU));
            } else {
                *out++ = (char) (0xE0U | (ch >> 12));
                *out++ = (char) (0x80U | ((ch >> 6) & 0x3FU));
                *out++ = (char) (0x80U | (ch & 0x3FU));
            }
            return out;
        }

        static int javan_utf8_length_from_utf16(const unsigned short* values, int offset, int count) {
            int length = 0;
            int index = offset;
            int end = offset + count;
            while (index < end) {
                int char_length = javan_modified_utf8_char_length(values[index]);
                if (length > INT_MAX - char_length) {
                    javan_panic("string length overflow");
                }
                length += char_length;
                index++;
            }
            return length;
        }

        static char* javan_utf8_write_from_utf16(char* out, const unsigned short* values, int offset, int count) {
            int index = offset;
            int end = offset + count;
            while (index < end) {
                out = javan_modified_utf8_write_char(out, values[index]);
                index++;
            }
            return out;
        }

        void* javan_string_from_chars(void* array, int offset, int count) {
            javan_char_array* chars = (javan_char_array*) javan_array_checked(array);
            javan_array_kind_checked((javan_array_header*) chars, JAVAN_ARRAY_KIND_CHAR);
            if (offset < 0 || count < 0 || offset > chars->length || count > chars->length - offset) {
                javan_panic("string index out of bounds");
            }
            int length = javan_utf8_length_from_utf16(chars->values, offset, count);
            void** javan_string_chars_roots[] = {
                (void**) &chars
            };
            javan_root_frame_push(javan_string_chars_roots, 1);
            char* result = javan_string_alloc((unsigned long) length + 1);
            char* out = javan_utf8_write_from_utf16(result, chars->values, offset, count);
            *out = '\\0';
            javan_root_frame_pop(javan_string_chars_roots);
            return result;
        }

        static unsigned int javan_utf8_decode_replacing(const unsigned char* bytes, int length, int* index) {
            int start = *index;
            unsigned int first = bytes[start];
            int width;
            unsigned int code_point;
            if (first < 0x80U) {
                *index = start + 1;
                return first;
            }
            if (first >= 0xC2U && first <= 0xDFU) {
                width = 2;
                code_point = first & 0x1FU;
            } else if (first >= 0xE0U && first <= 0xEFU) {
                width = 3;
                code_point = first & 0x0FU;
            } else if (first >= 0xF0U && first <= 0xF4U) {
                width = 4;
                code_point = first & 0x07U;
            } else {
                *index = start + 1;
                return 0xFFFDU;
            }
            for (int part = 1; part < width; part++) {
                if (part >= length - start) {
                    *index = start + part;
                    return 0xFFFDU;
                }
                unsigned int next = bytes[start + part];
                if ((next & 0xC0U) != 0x80U
                    || (part == 1 && first == 0xE0U && next < 0xA0U)
                    || (part == 1 && first == 0xF0U && next < 0x90U)
                    || (part == 1 && first == 0xF4U && next > 0x8FU)) {
                    *index = start + part;
                    return 0xFFFDU;
                }
                code_point = (code_point << 6) | (next & 0x3FU);
            }
            *index = start + width;
            if (code_point >= 0xD800U && code_point <= 0xDFFFU) return 0xFFFDU;
            return code_point;
        }

        void* javan_string_from_utf8_java(void* array, int offset, int count, int ranged) {
            if (array == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            javan_byte_array* bytes = (javan_byte_array*) javan_array_checked(array);
            if (!ranged) {
                offset = 0;
                count = bytes->length;
            }
            if (offset < 0 || count < 0 || offset > bytes->length || count > bytes->length - offset) {
                javan_pending_throw("java/lang/StringIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            void* root = array;
            void** roots[] = { &root };
            javan_root_frame_push(roots, 1);
            unsigned long byte_length = 0;
            for (int index = 0; index < count;) {
                unsigned int value = javan_utf8_decode_replacing((const unsigned char*) bytes->values + offset, count, &index);
                unsigned long size = value > 0xFFFFU ? 6UL : (unsigned long) javan_modified_utf8_char_length((int) value);
                if (byte_length > ULONG_MAX - size - 1UL) {
                    javan_root_frame_pop(roots);
                    javan_pending_throw("java/lang/OutOfMemoryError", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    return NULL;
                }
                byte_length += size;
            }
            char* result = javan_string_alloc(byte_length + 1UL);
            char* out = result;
            bytes = (javan_byte_array*) root;
            for (int index = 0; index < count;) {
                unsigned int value = javan_utf8_decode_replacing((const unsigned char*) bytes->values + offset, count, &index);
                if (value > 0xFFFFU) {
                    unsigned int adjusted = value - 0x10000U;
                    out = javan_modified_utf8_write_char(out, (int) (0xD800U + (adjusted >> 10)));
                    out = javan_modified_utf8_write_char(out, (int) (0xDC00U + (adjusted & 0x3FFU)));
                } else {
                    out = javan_modified_utf8_write_char(out, (int) value);
                }
            }
            *out = '\\0';
            javan_root_frame_pop(roots);
            return result;
        }

        void* javan_string_from_utf8_charset_java(void* array, int offset, int count, int ranged, void* charset) {
            if (charset == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            (void) javan_charset_utf8_checked(charset);
            return javan_string_from_utf8_java(array, offset, count, ranged);
        }

        void javan_string_from_utf8_charset_java_into(void** result, void* array, int offset, int count, int ranged, void* charset) {
            if (result == NULL) javan_panic("invalid String result");
            javan_runtime_lock_enter();
            *result = javan_string_from_utf8_charset_java(array, offset, count, ranged, charset);
            javan_runtime_lock_leave();
        }

        void javan_string_from_utf8_java_into(void** result, void* array, int offset, int count, int ranged) {
            if (result == NULL) javan_panic("invalid String result");
            javan_runtime_lock_enter();
            *result = javan_string_from_utf8_java(array, offset, count, ranged);
            javan_runtime_lock_leave();
        }

        void javan_string_from_chars_into(void** result, void* array, int offset, int count) {
            if (result == NULL) {
                javan_panic("invalid String result");
            }
            javan_runtime_lock_enter();
            *result = javan_string_from_chars(array, offset, count);
            javan_runtime_lock_leave();
        }

        """;
    private static final String SOURCE_ARRAYS_TAIL_STRINGS = """
        static unsigned int javan_utf8_next_code_point(const unsigned char** cursor, int modified_utf8) {
            const unsigned char* current = *cursor;
            unsigned char first = *current;
            if ((first & 0x80U) == 0U) {
                *cursor = current + 1;
                return first;
            }
            if (first == 0xC0U && current[1] == 0x80U) {
                if (modified_utf8 == 0) {
                    javan_panic("invalid UTF-8 string");
                }
                *cursor = current + 2;
                return 0U;
            }
            if (first >= 0xC2U && first <= 0xDFU) {
                unsigned char second = current[1];
                if ((second & 0xC0U) != 0x80U) {
                    javan_panic("invalid UTF-8 string");
                }
                *cursor = current + 2;
                return ((unsigned int) (first & 0x1FU) << 6)
                    | (unsigned int) (second & 0x3FU);
            }
            if (first >= 0xE0U && first <= 0xEFU) {
                unsigned char second = current[1];
                if ((second & 0xC0U) != 0x80U) {
                    javan_panic("invalid UTF-8 string");
                }
                unsigned char third = current[2];
                if ((third & 0xC0U) != 0x80U || (first == 0xE0U && second < 0xA0U)) {
                    javan_panic("invalid UTF-8 string");
                }
                *cursor = current + 3;
                return ((unsigned int) (first & 0x0FU) << 12)
                    | ((unsigned int) (second & 0x3FU) << 6)
                    | (unsigned int) (third & 0x3FU);
            }
            if (first >= 0xF0U && first <= 0xF4U) {
                unsigned char second = current[1];
                if ((second & 0xC0U) != 0x80U) {
                    javan_panic("invalid UTF-8 string");
                }
                unsigned char third = current[2];
                if ((third & 0xC0U) != 0x80U) {
                    javan_panic("invalid UTF-8 string");
                }
                unsigned char fourth = current[3];
                if ((fourth & 0xC0U) != 0x80U
                    || (first == 0xF0U && second < 0x90U)
                    || (first == 0xF4U && second > 0x8FU)) {
                    javan_panic("invalid UTF-8 string");
                }
                *cursor = current + 4;
                return ((unsigned int) (first & 0x07U) << 18)
                    | ((unsigned int) (second & 0x3FU) << 12)
                    | ((unsigned int) (third & 0x3FU) << 6)
                    | (unsigned int) (fourth & 0x3FU);
            }
            javan_panic("invalid UTF-8 string");
            return 0U;
        }

        static int javan_utf16_length_from_utf8(const char* value) {
            if (value == NULL) {
                javan_panic("null string");
            }
            const unsigned char* start = (const unsigned char*) value;
            const unsigned char* current = (const unsigned char*) value;
            while (*current != 0U && (*current & 0x80U) == 0U) {
                current++;
            }
            size_t ascii_length = (size_t) (current - start);
            if (ascii_length > (size_t) INT_MAX) {
                javan_panic("string length overflow");
            }
            int length = (int) ascii_length;
            while (*current != 0U) {
                unsigned int code_point = javan_utf8_next_code_point(&current, 1);
                if (length > INT_MAX - (code_point > 0xFFFFU ? 2 : 1)) {
                    javan_panic("string length overflow");
                }
                length += code_point > 0xFFFFU ? 2 : 1;
            }
            return length;
        }

        static int javan_utf16_next_char(const unsigned char** cursor, int* pending_low_surrogate) {
            if (*pending_low_surrogate >= 0) {
                int value = *pending_low_surrogate;
                *pending_low_surrogate = -1;
                return value;
            }
            unsigned int code_point = javan_utf8_next_code_point(cursor, 1);
            if (code_point <= 0xFFFFU) {
                return (int) code_point;
            }
            unsigned int adjusted = code_point - 0x10000U;
            *pending_low_surrogate = (int) (0xDC00U + (adjusted & 0x3FFU));
            return (int) (0xD800U + (adjusted >> 10));
        }

        void javan_string_to_char_array_into(void** result, const char* value) {
            if (result == NULL) {
                javan_panic("invalid character array result");
            }
            javan_runtime_lock_enter();
            *result = NULL;
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            void* source_root = (void*) value;
            void** roots[] = { &source_root };
            javan_root_frame_push(roots, 1);
            int length = javan_utf16_length_from_utf8((const char*) source_root);
            javan_char_array* chars = (javan_char_array*) javan_char_array_new(length);
            *result = chars;
            const unsigned char* cursor = (const unsigned char*) source_root;
            int pending = -1;
            for (int i = 0; i < length; i++) {
                chars->values[i] = (unsigned short) javan_utf16_next_char(&cursor, &pending);
            }
            javan_root_frame_pop(roots);
            javan_runtime_lock_leave();
        }

        void* javan_string_to_char_array(const char* value) {
            void* result = NULL;
            javan_string_to_char_array_into(&result, value);
            return result;
        }

        void* javan_string_from_utf16(JavanUtf16View value) {
            if (value.data == NULL) {
                return NULL;
            }
            int length = 0;
            for (int i = 0; i < value.length; i++) {
                int size = javan_modified_utf8_char_length(value.data[i]);
                if (length > INT_MAX - size) {
                    javan_panic("string length overflow");
                }
                length += size;
            }
            char* result = javan_string_alloc((unsigned long) length + 1UL);
            char* cursor = result;
            for (int i = 0; i < value.length; i++) {
                cursor = javan_modified_utf8_write_char(cursor, value.data[i]);
            }
            *cursor = '\\0';
            return result;
        }

        void javan_character_code_point_to_string_into(void** result, int value) {
            if (result == NULL) {
                javan_panic("invalid character string result");
            }
            javan_runtime_lock_enter();
            *result = NULL;
            if (!javan_character_is_valid_code_point(value)) {
                javan_pending_throw("java/lang/IllegalArgumentException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            uint16_t chars[2];
            int length = javan_character_char_count(value);
            if (length == 1) {
                chars[0] = (uint16_t) value;
            } else {
                chars[0] = (uint16_t) javan_character_high_surrogate(value);
                chars[1] = (uint16_t) javan_character_low_surrogate(value);
            }
            JavanUtf16View view = { chars, length };
            *result = javan_string_from_utf16(view);
            javan_runtime_lock_leave();
        }

        void* javan_character_code_point_to_string(int value) {
            void* result = NULL;
            javan_character_code_point_to_string_into(&result, value);
            return result;
        }

        JavanUtf16String javan_string_export_utf16(const char* value) {
            JavanUtf16String result = { NULL, 0 };
            if (value == NULL) {
                return result;
            }
            result.length = javan_utf16_length_from_utf8(value);
            void* source_root = (void*) value;
            void** roots[] = { &source_root };
            javan_root_frame_push(roots, 1);
            result.data = (uint16_t*) javan_export_alloc((unsigned long) result.length * sizeof(uint16_t));
            const unsigned char* cursor = (const unsigned char*) source_root;
            int pending = -1;
            for (int i = 0; i < result.length; i++) {
                result.data[i] = (uint16_t) javan_utf16_next_char(&cursor, &pending);
            }
            javan_root_frame_pop(roots);
            return result;
        }

        static int javan_utf16_char_at_utf8(const char* value, int index) {
            if (value == NULL || index < 0) {
                return -1;
            }
            const unsigned char* current = (const unsigned char*) value;
            int current_index = 0;
            int pending_low_surrogate = -1;
            if (value == javan_utf16_cursor_cache_value && index >= javan_utf16_cursor_cache_index) {
                current = javan_utf16_cursor_cache_position;
                current_index = javan_utf16_cursor_cache_index;
                pending_low_surrogate = javan_utf16_cursor_cache_pending_low_surrogate;
            }
            while (*current != 0U || pending_low_surrogate >= 0) {
                int character = javan_utf16_next_char(&current, &pending_low_surrogate);
                if (current_index == index) {
                    javan_utf16_cursor_cache_value = value;
                    javan_utf16_cursor_cache_position = current;
                    javan_utf16_cursor_cache_index = current_index + 1;
                    javan_utf16_cursor_cache_pending_low_surrogate = pending_low_surrogate;
                    return character;
                }
                current_index++;
            }
            return -1;
        }

        static void javan_utf16_cursor_cache_invalidate(const char* value) {
            if (value == javan_utf16_cursor_cache_value) {
                javan_utf16_cursor_cache_value = NULL;
                javan_utf16_cursor_cache_position = NULL;
                javan_utf16_cursor_cache_index = 0;
                javan_utf16_cursor_cache_pending_low_surrogate = -1;
            }
        }

        static int javan_string_has_standard_utf8_code_point(const char* value) {
            const unsigned char* current = (const unsigned char*) value;
            while (*current != 0U) {
                if (*current >= 0xF0U && *current <= 0xF4U) {
                    return 1;
                }
                current++;
            }
            return 0;
        }

        static int javan_utf16_byte_offset(const char* value, int index) {
            if (index < 0) {
                javan_panic("string index out of bounds");
            }
            const unsigned char* start = (const unsigned char*) value;
            const unsigned char* current = start;
            int current_index = 0;
            while (*current != 0U) {
                if (current_index == index) {
                    return (int) (current - start);
                }
                (void) javan_utf8_next_code_point(&current, 1);
                current_index++;
            }
            if (current_index == index) {
                return (int) (current - start);
            }
            javan_panic("string index out of bounds");
            return 0;
        }

        static int javan_utf16_length_to_byte_offset(const char* value, const char* end) {
            const unsigned char* current = (const unsigned char*) value;
            const unsigned char* limit = (const unsigned char*) end;
            int length = 0;
            while (current < limit) {
                (void) javan_utf8_next_code_point(&current, 1);
                length++;
            }
            if (current != limit) {
                javan_panic("invalid UTF-8 string boundary");
            }
            return length;
        }

        static const unsigned char* javan_utf16_skip(const char* value, int offset, int* pending) {
            const unsigned char* cursor = (const unsigned char*) value;
            for (int index = 0; index < offset; index++) {
                (void) javan_utf16_next_char(&cursor, pending);
            }
            return cursor;
        }

        static int javan_string_region_matches(const char* left, int left_offset, const char* right, int right_offset, int count) {
            /* Callers validate the UTF-16 ranges. Keep each string's decoding position local. */
            if (count == 0) {
                return 1;
            }
            int left_pending = -1;
            int right_pending = -1;
            const unsigned char* left_cursor = javan_utf16_skip(left, left_offset, &left_pending);
            const unsigned char* right_cursor = javan_utf16_skip(right, right_offset, &right_pending);
            for (int index = 0; index < count; index++) {
                if (javan_utf16_next_char(&left_cursor, &left_pending)
                    != javan_utf16_next_char(&right_cursor, &right_pending)) {
                    return 0;
                }
            }
            return 1;
        }

        int javan_string_length(const char* value) {
            return javan_utf16_length_from_utf8(value);
        }

        int javan_string_length_java(const char* value) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return javan_string_length(value);
        }

        void javan_string_get_chars(const char* value, int begin, int end, void* destination, int destination_offset) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return;
            }
            int length = javan_utf16_length_from_utf8(value);
            if (begin < 0 || end < begin || end > length) {
                javan_pending_throw("java/lang/StringIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return;
            }
            if (destination == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return;
            }
            javan_char_array* chars = (javan_char_array*) destination;
            int count = end - begin;
            if (destination_offset < 0 || destination_offset > chars->length || count > chars->length - destination_offset) {
                javan_pending_throw("java/lang/StringIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return;
            }
            if (count == 0) return;
            const unsigned char* cursor = (const unsigned char*) value;
            int pending = -1;
            for (int i = 0; i < end; i++) {
                int character = javan_utf16_next_char(&cursor, &pending);
                if (i >= begin) chars->values[destination_offset + (i - begin)] = (unsigned short) character;
            }
        }

        int javan_string_hash_code(const char* value) {
            if (value == NULL) {
                javan_panic("null string");
            }
            const unsigned char* current = (const unsigned char*) value;
            uint32_t hash = 0U;
            while (*current != 0U) {
                unsigned int code_point = javan_utf8_next_code_point(&current, 1);
                if (code_point <= 0xFFFFU) {
                    hash = (hash * 31U) + code_point;
                } else {
                    unsigned int adjusted = code_point - 0x10000U;
                    hash = (hash * 31U) + 0xD800U + (adjusted >> 10);
                    hash = (hash * 31U) + 0xDC00U + (adjusted & 0x3FFU);
                }
            }
            return (int) hash;
        }

        int javan_string_hash_code_java(const char* value) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return javan_string_hash_code(value);
        }

        int javan_string_is_empty(const char* value) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return *value == '\\0';
        }

        int javan_string_is_blank(const char* value) {
            if (value == NULL) {
                javan_panic("null string");
            }
            const unsigned char* current = (const unsigned char*) value;
            while (*current != 0U) {
                unsigned int code_point = javan_utf8_next_code_point(&current, 1);
                if (!javan_character_is_whitespace((int) code_point)) {
                    return 0;
                }
            }
            return 1;
        }

        int javan_string_is_blank_java(const char* value) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return javan_string_is_blank(value);
        }

        int javan_string_char_at(const char* value, int index) {
            int result = javan_utf16_char_at_utf8(value, index);
            if (result < 0) {
                javan_panic("string index out of bounds");
            }
            return result;
        }

        int javan_string_char_at_java(const char* value, int index) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            int result = javan_utf16_char_at_utf8(value, index);
            if (result < 0) {
                javan_pending_throw("java/lang/StringIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return result;
        }

        int javan_string_code_point_at(const char* value, int index) {
            int first = javan_string_char_at_java(value, index);
            if (javan_pending_has()) {
                return 0;
            }
            if (first >= 0xd800 && first <= 0xdbff) {
                int second = javan_utf16_char_at_utf8(value, index + 1);
                if (second >= 0xdc00 && second <= 0xdfff) {
                    return javan_character_to_code_point(first, second);
                }
            }
            return first;
        }

        int javan_string_code_point_before(const char* value, int index) {
            int last = javan_string_char_at_java(value, index <= 0 ? -1 : index - 1);
            if (javan_pending_has()) {
                return 0;
            }
            if (last >= 0xdc00 && last <= 0xdfff && index >= 2) {
                int previous = javan_utf16_char_at_utf8(value, index - 2);
                if (previous >= 0xd800 && previous <= 0xdbff) {
                    return javan_character_to_code_point(previous, last);
                }
            }
            return last;
        }

        int javan_string_code_point_count(const char* value, int begin, int end) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            int length = javan_string_length(value);
            if (begin < 0 || end < begin || end > length) {
                javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            const unsigned char* cursor = (const unsigned char*) value;
            int pending_low_surrogate = -1;
            int previous = -1;
            int count = 0;
            for (int index = 0; index < end; index++) {
                int current = javan_utf16_next_char(&cursor, &pending_low_surrogate);
                if (index < begin) {
                    continue;
                }
                if (!(previous >= 0xd800 && previous <= 0xdbff && current >= 0xdc00 && current <= 0xdfff)) {
                    count++;
                }
                previous = current;
            }
            return count;
        }

        int javan_string_offset_by_code_points(const char* value, int index, int distance) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            int length = javan_string_length(value);
            if (index < 0 || index > length) {
                javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            if (distance == 0) {
                return index;
            }
            int position = 0;
            int limit = length;
            int steps = distance;
            if (distance < 0) {
                int preceding = javan_string_code_point_count(value, 0, index);
                if (distance < -preceding) {
                    javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    return 0;
                }
                steps = preceding + distance;
                limit = index;
            }
            const unsigned char* cursor = (const unsigned char*) value;
            int pending_low_surrogate = -1;
            if (distance >= 0) {
                while (position < index) {
                    (void) javan_utf16_next_char(&cursor, &pending_low_surrogate);
                    position++;
                }
            }
            while (steps > 0) {
                if (position >= limit) {
                    javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    return 0;
                }
                int first = javan_utf16_next_char(&cursor, &pending_low_surrogate);
                position++;
                if (first >= 0xd800 && first <= 0xdbff && position < limit) {
                    const unsigned char* saved_cursor = cursor;
                    int saved_pending = pending_low_surrogate;
                    int second = javan_utf16_next_char(&cursor, &pending_low_surrogate);
                    if (second >= 0xdc00 && second <= 0xdfff) {
                        position++;
                    } else {
                        cursor = saved_cursor;
                        pending_low_surrogate = saved_pending;
                    }
                }
                steps--;
            }
            return position;
        }

        int javan_string_index_of_char(const char* value, int ch) {
            return javan_string_index_of_char_from(value, ch, 0);
        }

        static int javan_string_search_code_point(const char* value, int ch, int from_index, int backwards) {
            int length = javan_string_length(value);
            if (length == 0 || ch < 0 || ch > 0x10ffff || (backwards && from_index < 0)) {
                return -1;
            }
            int start = from_index < 0 ? 0 : from_index;
            if (!backwards && start >= length) {
                return -1;
            }
            int limit = length - 1;
            if (backwards && from_index < limit) {
                limit = from_index;
                if (ch > 0xffff) {
                    limit++;
                }
            }
            int high = ch > 0xffff ? 0xd800 + ((ch - 0x10000) >> 10) : -1;
            int low = ch > 0xffff ? 0xdc00 + ((ch - 0x10000) & 0x3ff) : -1;
            int previous = -1;
            int result = -1;
            const unsigned char* cursor = (const unsigned char*) value;
            int pending_low_surrogate = -1;
            for (int index = 0; index <= limit; index++) {
                int current = javan_utf16_next_char(&cursor, &pending_low_surrogate);
                int candidate = ch > 0xffff ? index - 1 : index;
                int match = ch > 0xffff ? previous == high && current == low : current == ch;
                if (match && (backwards ? candidate <= from_index : candidate >= start)) {
                    if (!backwards) {
                        return candidate;
                    }
                    result = candidate;
                }
                previous = current;
            }
            return result;
        }

        static int javan_string_range_start(const char* value, int begin, int end,
            const unsigned char** start, int* start_pending) {
            if (begin < 0 || begin > end) {
                javan_pending_throw("java/lang/StringIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            const unsigned char* cursor = (const unsigned char*) value;
            int pending = -1;
            for (int index = 0; index < end; index++) {
                if (index == begin) {
                    *start = cursor;
                    *start_pending = pending;
                }
                if (*cursor == 0U && pending < 0) {
                    javan_pending_throw("java/lang/StringIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    return 0;
                }
                (void) javan_utf16_next_char(&cursor, &pending);
            }
            if (begin == end) {
                *start = cursor;
                *start_pending = pending;
            }
            return 1;
        }

        int javan_string_index_of_code_point_range(const char* value, int ch, int begin, int end) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            const unsigned char* cursor = NULL;
            int pending = -1;
            if (!javan_string_range_start(value, begin, end, &cursor, &pending)) {
                return 0;
            }
            if (ch < 0 || ch > 0x10ffff) {
                return -1;
            }
            int high = ch > 0xffff ? 0xd800 + ((ch - 0x10000) >> 10) : -1;
            int low = ch > 0xffff ? 0xdc00 + ((ch - 0x10000) & 0x3ff) : -1;
            int previous = -1;
            for (int index = begin; index < end; index++) {
                int current = javan_utf16_next_char(&cursor, &pending);
                if (ch <= 0xffff && current == ch) {
                    return index;
                }
                if (ch > 0xffff && previous == high && current == low) {
                    return index - 1;
                }
                previous = current;
            }
            return -1;
        }

        int javan_string_index_of_string_range(const char* value, const char* needle, int begin, int end) {
            if (value == NULL || needle == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            const unsigned char* cursor = NULL;
            int pending = -1;
            if (!javan_string_range_start(value, begin, end, &cursor, &pending)) {
                return 0;
            }
            if (*needle == 0) {
                return begin;
            }
            for (int index = begin; index < end; index++) {
                const unsigned char* candidate = cursor;
                const unsigned char* sought = (const unsigned char*) needle;
                int candidate_pending = pending;
                int sought_pending = -1;
                int position = index;
                int matches = 1;
                while (position < end && (*sought != 0U || sought_pending >= 0)) {
                    if (javan_utf16_next_char(&candidate, &candidate_pending) != javan_utf16_next_char(&sought, &sought_pending)) {
                        matches = 0;
                        break;
                    }
                    position++;
                }
                if (matches && *sought == 0U && sought_pending < 0) {
                    return index;
                }
                (void) javan_utf16_next_char(&cursor, &pending);
            }
            return -1;
        }

        int javan_string_search_code_point_java(const char* value, int ch, int from_index, int backwards) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return javan_string_search_code_point(value, ch, from_index, backwards);
        }

        int javan_string_index_of_char_from(const char* value, int ch, int from_index) {
            return javan_string_search_code_point(value, ch, from_index, 0);
        }

        int javan_string_search_string_java(const char* value, const char* needle, int from_index, int backwards) {
            if (value == NULL || needle == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return backwards ? javan_string_last_index_of_string_from(value, needle, from_index)
                : javan_string_index_of_string_from(value, needle, from_index);
        }

        int javan_string_index_of_string(const char* value, const char* needle) {
            return javan_string_index_of_string_from(value, needle, 0);
        }

        int javan_string_index_of_string_from(const char* value, const char* needle, int from_index) {
            if (value == NULL || needle == NULL) {
                javan_panic("null string");
            }
            int length = javan_string_length(value);
            int needle_length = javan_string_length(needle);
            int start = from_index < 0 ? 0 : from_index;
            if (needle_length == 0) {
                return start > length ? length : start;
            }
            if (start > length - needle_length) {
                return -1;
            }
            if (javan_string_has_standard_utf8_code_point(value) == 0
                && javan_string_has_standard_utf8_code_point(needle) == 0) {
                int start_offset = javan_utf16_byte_offset(value, start);
                const char* match = strstr(value + start_offset, needle);
                return match == NULL ? -1 : javan_utf16_length_to_byte_offset(value, match);
            }
            for (int index = start; index <= length - needle_length; index++) {
                if (javan_string_region_matches(value, index, needle, 0, needle_length)) {
                    return index;
                }
            }
            return -1;
        }

        int javan_string_last_index_of_char(const char* value, int ch) {
            return javan_string_last_index_of_char_from(value, ch, INT_MAX);
        }

        int javan_string_last_index_of_char_from(const char* value, int ch, int from_index) {
            return javan_string_search_code_point(value, ch, from_index, 1);
        }

        int javan_string_last_index_of_string(const char* value, const char* needle) {
            int length = javan_string_length(value);
            return javan_string_last_index_of_string_from(value, needle, length);
        }

        int javan_string_last_index_of_string_from(const char* value, const char* needle, int from_index) {
            if (value == NULL || needle == NULL) {
                javan_panic("null string");
            }
            int length = javan_string_length(value);
            int needle_length = javan_string_length(needle);
            if (needle_length == 0) {
                if (from_index < 0) {
                    return -1;
                }
                return from_index > length ? length : from_index;
            }
            if (needle_length > length || from_index < 0) {
                return -1;
            }
            int start = from_index > length - needle_length ? length - needle_length : from_index;
            for (int index = start; index >= 0; index--) {
                if (javan_string_region_matches(value, index, needle, 0, needle_length)) {
                    return index;
                }
            }
            return -1;
        }

        int javan_string_equals(const char* left, const char* right) {
            if (left == NULL || right == NULL) {
                return left == right;
            }
            int left_length = javan_string_length(left);
            int right_length = javan_string_length(right);
            return left_length == right_length && javan_string_region_matches(left, 0, right, 0, left_length);
        }

        int javan_string_contains(const char* left, const char* right) {
            if (left == NULL || right == NULL) {
                javan_panic("null string");
            }
            return javan_string_index_of_string(left, right) >= 0;
        }

        int javan_string_contains_use_builtin(const char* left, void* needle) {
            return left == NULL || needle == NULL || javan_registered_type_id(needle) == 0;
        }

        int javan_string_contains_java(const char* left, void* needle) {
            if (left == NULL || needle == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_allocation_metadata allocation;
            if (javan_find_allocation(needle, &allocation) == 0) {
                if (javan_runtime_class_registry_contains(needle) != 0 || javan_registered_type_id(needle) != 0) {
                    javan_panic("unsupported CharSequence implementation in String.contains");
                }
                return javan_string_index_of_string(left, (const char*) needle) >= 0;
            }
            if (allocation.kind == JAVAN_HEAP_KIND_RUNTIME && allocation.runtime_kind == JAVAN_RUNTIME_KIND_STRING) {
                return javan_string_index_of_string(left, (const char*) needle) >= 0;
            }
            if (allocation.kind != JAVAN_HEAP_KIND_RUNTIME || allocation.runtime_kind != JAVAN_RUNTIME_KIND_STRING_BUILDER) {
                javan_panic("unsupported CharSequence implementation in String.contains");
            }
            void* left_root = (void*) left;
            void* needle_root = needle;
            void* text_root = NULL;
            void** roots[] = { &left_root, &needle_root, &text_root };
            javan_root_frame_push(roots, 3);
            javan_runtime_lock_enter();
            text_root = javan_stringbuilder_to_string(needle_root);
            javan_runtime_lock_leave();
            int result = javan_string_index_of_string((const char*) left_root, (const char*) text_root) >= 0;
            javan_root_frame_pop(roots);
            return result;
        }

        int javan_string_starts_with_java(const char* left, const char* prefix, int from_index) {
            if (left == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            if (from_index < 0) {
                return 0;
            }
            if (prefix == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return javan_string_starts_with_from(left, prefix, from_index);
        }

        int javan_string_ends_with_java(const char* left, const char* suffix) {
            if (left == NULL || suffix == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            return javan_string_ends_with(left, suffix);
        }

        static int javan_unicode_case_fold(int code_point) {
            if (code_point < 0x80) {
                return code_point >= 'A' && code_point <= 'Z' ? code_point + ('a' - 'A') : code_point;
            }
            size_t low = 0;
            size_t high = sizeof(javan_unicode_case_folds) / sizeof(javan_unicode_case_folds[0]);
            while (low < high) {
                size_t middle = low + (high - low) / 2;
                int first = javan_unicode_case_folds[middle].first;
                if (code_point < first) {
                    high = middle;
                } else if (code_point > javan_unicode_case_folds[middle].last) {
                    low = middle + 1;
                } else {
                    int stride = javan_unicode_case_folds[middle].stride;
                    return (code_point - first) % stride == 0
                        ? code_point + javan_unicode_case_folds[middle].delta : code_point;
                }
            }
            return code_point;
        }

        typedef struct {
            const unsigned char* cursor;
            int pending;
            int remaining;
        } javan_utf16_region;

        static int javan_utf16_region_next_code_point(javan_utf16_region* region) {
            int first = javan_utf16_next_char(&region->cursor, &region->pending);
            region->remaining--;
            if (first >= 0xd800 && first <= 0xdbff && region->remaining > 0) {
                javan_utf16_region after_pair = *region;
                int second = javan_utf16_next_char(&after_pair.cursor, &after_pair.pending);
                if (second >= 0xdc00 && second <= 0xdfff) {
                    after_pair.remaining--;
                    *region = after_pair;
                    return 0x10000 + ((first - 0xd800) << 10) + second - 0xdc00;
                }
            }
            return first;
        }

        static int javan_string_region_matches_ignore_case(
            const char* left, int left_offset, const char* right, int right_offset, int count
        ) {
            javan_utf16_region left_region = {NULL, -1, count};
            javan_utf16_region right_region = {NULL, -1, count};
            left_region.cursor = javan_utf16_skip(left, left_offset, &left_region.pending);
            right_region.cursor = javan_utf16_skip(right, right_offset, &right_region.pending);
            /* Unicode 16 simple case mappings preserve the UTF-16 width of every code point. */
            while (left_region.remaining > 0 && right_region.remaining > 0) {
                int left_code_point = javan_utf16_region_next_code_point(&left_region);
                int right_code_point = javan_utf16_region_next_code_point(&right_region);
                if (left_code_point != right_code_point
                    && javan_unicode_case_fold(left_code_point) != javan_unicode_case_fold(right_code_point)) {
                    return 0;
                }
            }
            return left_region.remaining == right_region.remaining;
        }

        int javan_string_region_matches_java(
            const char* left, int ignore_case, int left_offset, const char* right, int right_offset, int count
        ) {
            if (left == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            if (left_offset < 0 || right_offset < 0 || left_offset > (long long) javan_string_length(left) - count) {
                return 0;
            }
            if (right == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            if (right_offset > (long long) javan_string_length(right) - count) {
                return 0;
            }
            if (count <= 0) {
                return 1;
            }
            return ignore_case != 0
                ? javan_string_region_matches_ignore_case(left, left_offset, right, right_offset, count)
                : javan_string_region_matches(left, left_offset, right, right_offset, count);
        }

        int javan_string_starts_with(const char* left, const char* prefix) {
            if (left == NULL || prefix == NULL) {
                javan_panic("null string");
            }
            int prefix_length = javan_string_length(prefix);
            int left_length = javan_string_length(left);
            return prefix_length <= left_length && javan_string_region_matches(left, 0, prefix, 0, prefix_length);
        }

        int javan_string_starts_with_from(const char* left, const char* prefix, int from_index) {
            if (left == NULL || prefix == NULL) {
                javan_panic("null string");
            }
            int left_length = javan_string_length(left);
            int prefix_length = javan_string_length(prefix);
            if (from_index < 0) {
                return 0;
            }
            if (from_index > left_length) {
                return 0;
            }
            if (prefix_length > left_length - from_index) {
                return 0;
            }
            return javan_string_region_matches(left, from_index, prefix, 0, prefix_length);
        }

        int javan_string_ends_with(const char* left, const char* suffix) {
            if (left == NULL || suffix == NULL) {
                javan_panic("null string");
            }
            int left_length = javan_string_length(left);
            int suffix_length = javan_string_length(suffix);
            if (suffix_length > left_length) {
                return 0;
            }
            return javan_string_region_matches(left, left_length - suffix_length, suffix, 0, suffix_length);
        }

        static void* javan_string_copy_utf16_range(const char* value, int begin, int end) {
            int byte_length = 0;
            const unsigned char* current = (const unsigned char*) value;
            int pending_low_surrogate = -1;
            for (int index = 0; index < end; index++) {
                int character = javan_utf16_next_char(&current, &pending_low_surrogate);
                if (index >= begin) {
                    int char_length = javan_modified_utf8_char_length(character);
                    if (byte_length > INT_MAX - char_length) {
                        javan_panic("string length overflow");
                    }
                    byte_length += char_length;
                }
            }
            void* source_root = (void*) value;
            void** javan_string_substring_roots[] = {
                (void**) &source_root
            };
            javan_root_frame_push(javan_string_substring_roots, 1);
            char* result = javan_string_alloc((unsigned long) byte_length + 1UL);
            char* out = result;
            current = (const unsigned char*) source_root;
            pending_low_surrogate = -1;
            for (int index = 0; index < end; index++) {
                int character = javan_utf16_next_char(&current, &pending_low_surrogate);
                if (index >= begin) {
                    out = javan_modified_utf8_write_char(out, character);
                }
            }
            *out = '\\0';
            javan_root_frame_pop(javan_string_substring_roots);
            return result;
        }

        int javan_string_replace_null_receiver(const char* value) {
            if (value != NULL) return 0;
            javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
            return 1;
        }

        void* javan_char_sequence_to_string_java(void* sequence) {
            if (sequence == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            javan_allocation_metadata allocation;
            if (javan_find_allocation(sequence, &allocation) == 0) {
                if (javan_runtime_class_registry_contains(sequence) != 0 || javan_registered_type_id(sequence) != 0) {
                    javan_panic("unsupported CharSequence implementation in String.replace");
                }
                return sequence;
            }
            if (allocation.kind == JAVAN_HEAP_KIND_RUNTIME && allocation.runtime_kind == JAVAN_RUNTIME_KIND_STRING) {
                return sequence;
            }
            if (allocation.kind == JAVAN_HEAP_KIND_RUNTIME && allocation.runtime_kind == JAVAN_RUNTIME_KIND_STRING_BUILDER) {
                void* root = sequence;
                void** roots[] = { &root };
                javan_root_frame_push(roots, 1);
                void* result = javan_stringbuilder_to_string(root);
                javan_root_frame_pop(roots);
                return result;
            }
            javan_panic("unsupported CharSequence implementation in String.replace");
            return NULL;
        }

        void javan_char_sequence_to_string_java_into(void** result, void* sequence) {
            if (result == NULL) javan_panic("invalid CharSequence result");
            javan_runtime_lock_enter();
            *result = javan_char_sequence_to_string_java(sequence);
            javan_runtime_lock_leave();
        }

        void* javan_string_replace_sequence_java(const char* value, const char* target, const char* replacement) {
            if (value == NULL || target == NULL || replacement == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            void* value_root = (void*) value;
            void* target_root = (void*) target;
            void* replacement_root = (void*) replacement;
            void** roots[] = { &value_root, &target_root, &replacement_root };
            javan_root_frame_push(roots, 3);
            int empty_target = *target == '\\0';
            int replacement_length = javan_string_length(replacement);
            unsigned long replacement_bytes = 0;
            const unsigned char* replacement_cursor = (const unsigned char*) replacement;
            int replacement_pending = -1;
            while (*replacement_cursor != 0U || replacement_pending >= 0) {
                int size = javan_modified_utf8_char_length(javan_utf16_next_char(&replacement_cursor, &replacement_pending));
                if (replacement_bytes > ULONG_MAX - (unsigned long) size - 1UL) {
                    javan_root_frame_pop(roots);
                    javan_pending_throw("java/lang/OutOfMemoryError", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    return NULL;
                }
                replacement_bytes += (unsigned long) size;
            }
            if (empty_target) {
                long long source_length = (long long) javan_string_length(value);
                if (source_length + (source_length + 1LL) * (long long) replacement_length > INT_MAX) {
                    javan_root_frame_pop(roots);
                    javan_pending_throw("java/lang/OutOfMemoryError", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    return NULL;
                }
            }
            unsigned long byte_length = 0;
            int result_length = 0;
            int matches_found = 0;
            char* result = NULL;
            for (int pass = 0; pass < 2; pass++) {
                const unsigned char* cursor = (const unsigned char*) value_root;
                int pending = -1;
                char* out = result;
                int insert = empty_target;
                while (insert || *cursor != 0U || pending >= 0) {
                    int matched = 0;
                    if (!insert && !empty_target) {
                        const unsigned char* candidate = cursor;
                        const unsigned char* sought = (const unsigned char*) target_root;
                        int candidate_pending = pending;
                        int sought_pending = -1;
                        matched = 1;
                        while (*sought != 0U || sought_pending >= 0) {
                            if ((*candidate == 0U && candidate_pending < 0)
                                || javan_utf16_next_char(&candidate, &candidate_pending)
                                    != javan_utf16_next_char(&sought, &sought_pending)) {
                                matched = 0;
                                break;
                            }
                        }
                        if (matched) {
                            cursor = candidate;
                            pending = candidate_pending;
                            matches_found = 1;
                        }
                    }
                    if (insert || matched) {
                        if (pass == 0) {
                            if (result_length > INT_MAX - replacement_length
                                || byte_length > ULONG_MAX - replacement_bytes - 1UL) {
                                javan_root_frame_pop(roots);
                                javan_pending_throw("java/lang/OutOfMemoryError", NULL, NULL, NULL, NULL, -1, -1, NULL);
                                return NULL;
                            }
                            result_length += replacement_length;
                            byte_length += replacement_bytes;
                        } else {
                            const unsigned char* part = (const unsigned char*) replacement_root;
                            int part_pending = -1;
                            while (*part != 0U || part_pending >= 0) {
                                out = javan_modified_utf8_write_char(out, javan_utf16_next_char(&part, &part_pending));
                            }
                        }
                        insert = 0;
                    } else {
                        int character = javan_utf16_next_char(&cursor, &pending);
                        if (pass == 0) {
                            int size = javan_modified_utf8_char_length(character);
                            if (result_length == INT_MAX || byte_length > ULONG_MAX - (unsigned long) size - 1UL) {
                                javan_root_frame_pop(roots);
                                javan_pending_throw("java/lang/OutOfMemoryError", NULL, NULL, NULL, NULL, -1, -1, NULL);
                                return NULL;
                            }
                            result_length++;
                            byte_length += (unsigned long) size;
                        } else out = javan_modified_utf8_write_char(out, character);
                        if (empty_target) insert = 1;
                    }
                }
                if (pass == 0) {
                    if (!empty_target && !matches_found) {
                        void* unchanged = value_root;
                        javan_root_frame_pop(roots);
                        return unchanged;
                    }
                    result = javan_string_alloc(byte_length + 1UL);
                } else {
                    *out = '\\0';
                }
            }
            javan_root_frame_pop(roots);
            return result;
        }

        void javan_string_replace_sequence_java_into(void** result, const char* value, const char* target, const char* replacement) {
            if (result == NULL) javan_panic("invalid string replacement result");
            javan_runtime_lock_enter();
            *result = javan_string_replace_sequence_java(value, target, replacement);
            javan_runtime_lock_leave();
        }

        void* javan_string_replace_char_java(const char* value, int old_ch, int new_ch) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            return javan_string_replace_char(value, old_ch, new_ch);
        }

        void* javan_string_replace_char(const char* value, int old_ch, int new_ch) {
            if (value == NULL) {
                javan_panic("null string");
            }
            int byte_length = 0;
            int found = 0;
            const unsigned char* current = (const unsigned char*) value;
            int pending_low_surrogate = -1;
            while (*current != 0U || pending_low_surrogate >= 0) {
                int character = javan_utf16_next_char(&current, &pending_low_surrogate);
                if (character == (old_ch & 0xffff)) {
                    found = 1;
                }
                int replacement = character == (old_ch & 0xffff) ? new_ch : character;
                int char_length = javan_modified_utf8_char_length(replacement);
                if (byte_length > INT_MAX - char_length) {
                    javan_panic("string length overflow");
                }
                byte_length += char_length;
            }
            if (!found) {
                return (void*) value;
            }
            void* source_root = (void*) value;
            void** javan_string_replace_roots[] = {
                (void**) &source_root
            };
            javan_root_frame_push(javan_string_replace_roots, 1);
            char* result = javan_string_alloc((unsigned long) byte_length + 1UL);
            char* out = result;
            current = (const unsigned char*) source_root;
            pending_low_surrogate = -1;
            while (*current != 0U || pending_low_surrogate >= 0) {
                int character = javan_utf16_next_char(&current, &pending_low_surrogate);
                out = javan_modified_utf8_write_char(
                    out,
                    character == (old_ch & 0xffff) ? new_ch : character
                );
            }
            *out = '\\0';
            javan_root_frame_pop(javan_string_replace_roots);
            return result;
        }

        void* javan_string_repeat(const char* value, int count) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            if (count < 0) {
                javan_pending_throw("java/lang/IllegalArgumentException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            int length = javan_string_length(value);
            unsigned long byte_length = strlen(value);
            if (count == 0 || length == 0) {
                return javan_string_copy("");
            }
            if (count == 1) {
                return javan_string_copy(value);
            }
            if (length > INT_MAX / count) {
                javan_pending_throw("java/lang/OutOfMemoryError", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            if (byte_length > (ULONG_MAX - 1UL) / (unsigned long) count) {
                javan_pending_throw("java/lang/OutOfMemoryError", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            unsigned long repeated_length = byte_length * (unsigned long) count;
            void* source_root = (void*) value;
            void** javan_string_repeat_roots[] = {
                (void**) &source_root
            };
            javan_root_frame_push(javan_string_repeat_roots, 1);
            char* result = javan_string_alloc(repeated_length + 1UL);
            for (int index = 0; index < count; index++) {
                memcpy(result + ((unsigned long) index * byte_length), (const char*) source_root, byte_length);
            }
            result[repeated_length] = '\\0';
            javan_root_frame_pop(javan_string_repeat_roots);
            return result;
        }

        static void* javan_string_strip_edges(const char* value, int leading, int trailing, int unicode_whitespace) {
            if (value == NULL) {
                javan_panic("null string");
            }
            const unsigned char* cursor = (const unsigned char*) value;
            int length = 0;
            int begin = -1;
            int end = 0;
            while (*cursor != 0U) {
                unsigned int code_point = javan_utf8_next_code_point(&cursor, 1);
                int width = code_point > 0xFFFFU ? 2 : 1;
                if (length > INT_MAX - width) {
                    javan_panic("string length overflow");
                }
                int whitespace = unicode_whitespace
                    ? javan_character_is_whitespace((int) code_point) : code_point <= 0x20U;
                if (!whitespace) {
                    if (begin < 0) {
                        begin = length;
                        if (leading && !trailing) {
                            return javan_string_substring_range(value, begin, javan_string_length(value));
                        }
                    }
                    end = length + width;
                }
                length += width;
            }
            if (begin < 0) {
                return javan_string_substring_range(value, 0, 0);
            }
            return javan_string_substring_range(value, leading ? begin : 0, trailing ? end : length);
        }

        void* javan_string_trim(const char* value) {
            return javan_string_strip_edges(value, 1, 1, 0);
        }

        void* javan_string_strip(const char* value) {
            return javan_string_strip_edges(value, 1, 1, 1);
        }

        void* javan_string_strip_leading(const char* value) {
            return javan_string_strip_edges(value, 1, 0, 1);
        }

        void* javan_string_strip_trailing(const char* value) {
            return javan_string_strip_edges(value, 0, 1, 1);
        }

        void* javan_string_to_lower_case(const char* value) {
            if (value == NULL) {
                javan_panic("null string");
            }
            int length = (int) strlen(value);
            void* source_root = (void*) value;
            void** javan_string_to_lower_roots[] = {
                (void**) &source_root
            };
            javan_root_frame_push(javan_string_to_lower_roots, 1);
            char* result = javan_string_alloc((unsigned long) length + 1UL);
            for (int index = 0; index < length; index++) {
                unsigned char ch = ((const unsigned char*) source_root)[index];
                if (ch >= 'A' && ch <= 'Z') {
                    result[index] = (char) (ch + 32);
                } else {
                    result[index] = (char) ch;
                }
            }
            result[length] = '\\0';
            javan_root_frame_pop(javan_string_to_lower_roots);
            return result;
        }

        void* javan_string_to_lower_case_locale(const char* value, void* locale) {
            javan_locale_checked(locale);
            if (value == NULL) {
                javan_panic("null string");
            }
            for (const unsigned char* cursor = (const unsigned char*) value; *cursor != 0; cursor++) {
                if (*cursor > 127) {
                    javan_panic("non-ASCII string case conversion requires the UTF-16 string model");
                }
            }
            return javan_string_to_lower_case(value);
        }

        static int javan_utf8_decimal_digit(const unsigned char** cursor) {
            static const unsigned short decimal_starts[] = {
                0x0660, 0x06F0, 0x07C0, 0x0966, 0x09E6, 0x0A66, 0x0AE6, 0x0B66,
                0x0BE6, 0x0C66, 0x0CE6, 0x0D66, 0x0DE6, 0x0E50, 0x0ED0, 0x0F20,
                0x1040, 0x1090, 0x17E0, 0x1810, 0x1946, 0x19D0, 0x1A80, 0x1A90,
                0x1B50, 0x1BB0, 0x1C40, 0x1C50, 0xA620, 0xA8D0, 0xA900, 0xA9D0,
                0xA9F0, 0xAA50, 0xABF0, 0xFF10
            };
            const unsigned char* value = *cursor;
            unsigned int code_point;
            if (*value >= '0' && *value <= '9') {
                *cursor = value + 1;
                return (int) (*value - '0');
            }
            if (*value >= 0xC2U && *value <= 0xDFU) {
                if (value[1] == 0U || (value[1] & 0xC0U) != 0x80U) {
                    return -1;
                }
                code_point = ((unsigned int) (*value & 0x1FU) << 6)
                    | (unsigned int) (value[1] & 0x3FU);
                *cursor = value + 2;
            } else if (*value >= 0xE0U && *value <= 0xEFU) {
                if (value[1] == 0U || value[2] == 0U
                    || (value[1] & 0xC0U) != 0x80U
                    || (value[2] & 0xC0U) != 0x80U
                    || (*value == 0xE0U && value[1] < 0xA0U)
                    || (*value == 0xEDU && value[1] >= 0xA0U)) {
                    return -1;
                }
                code_point = ((unsigned int) (*value & 0x0FU) << 12)
                    | ((unsigned int) (value[1] & 0x3FU) << 6)
                    | (unsigned int) (value[2] & 0x3FU);
                *cursor = value + 3;
            } else {
                return -1;
            }
            int low = 0;
            int high = (int) (sizeof(decimal_starts) / sizeof(decimal_starts[0])) - 1;
            while (low <= high) {
                const int middle = low + (high - low) / 2;
                const unsigned int start = decimal_starts[middle];
                if (code_point < start) {
                    high = middle - 1;
                } else if (code_point > start + 9U) {
                    low = middle + 1;
                } else {
                    return (int) (code_point - start);
                }
            }
            return -1;
        }

        static int javan_decimal_parse(
            const char* value,
            long long negative_limit,
            long long positive_limit,
            long long* parsed
        ) {
            if (value == NULL) {
                return 1;
            }
            const unsigned char* cursor = (const unsigned char*) value;
            if (*cursor == 0U) {
                return 2;
            }
            int negative = 0;
            if (*cursor == '-' || *cursor == '+') {
                negative = *cursor == '-';
                cursor++;
                if (*cursor == 0U) {
                    return 2;
                }
            }
            const long long limit = negative ? negative_limit : positive_limit;
            const long long multiply_limit = limit / 10LL;
            long long result = 0LL;
            while (*cursor != 0U) {
                const int digit = javan_utf8_decimal_digit(&cursor);
                if (digit < 0 || result < multiply_limit) {
                    return 2;
                }
                result *= 10LL;
                if (result < limit + digit) {
                    return 2;
                }
                result -= digit;
            }
            *parsed = negative ? result : -result;
            return 0;
        }

        int javan_decimal_parse_status(
            const char* value,
            long long negative_limit,
            long long positive_limit
        ) {
            long long parsed = 0LL;
            return javan_decimal_parse(value, negative_limit, positive_limit, &parsed);
        }

        long long javan_decimal_parse_value(
            const char* value,
            long long negative_limit,
            long long positive_limit
        ) {
            long long parsed = 0LL;
            if (javan_decimal_parse(value, negative_limit, positive_limit, &parsed) != 0) {
                javan_panic("decimal parse value requested for invalid input");
            }
            return parsed;
        }

        void* javan_decimal_parse_message(const char* value, int status) {
            if (status == 1) {
                return (void*) "Cannot parse null string";
            }
            if (value == NULL) {
                javan_panic("decimal parse failure is missing its input");
            }
            static const char prefix[] = "For input string: \\"";
            static const char suffix[] = "\\"";
            const unsigned long prefix_length = (unsigned long) strlen(prefix);
            const unsigned long value_length = (unsigned long) strlen(value);
            const unsigned long suffix_length = (unsigned long) strlen(suffix);
            if (value_length > ULONG_MAX - prefix_length - suffix_length - 1UL) {
                javan_panic("decimal parse failure message is too large");
            }
            void* source_root = (void*) value;
            void** roots[] = {
                (void**) &source_root
            };
            javan_root_frame_push(roots, 1);
            char* result = javan_string_alloc(
                prefix_length + value_length + suffix_length + 1UL
            );
            memcpy(result, prefix, prefix_length);
            memcpy(result + prefix_length, source_root, value_length);
            memcpy(result + prefix_length + value_length, suffix, suffix_length);
            result[prefix_length + value_length + suffix_length] = '\\0';
            javan_root_frame_pop(roots);
            return result;
        }

        int javan_boolean_parse(const char* value) {
            if (value == NULL) {
                return 0;
            }
            return (value[0] == 't' || value[0] == 'T')
                && (value[1] == 'r' || value[1] == 'R')
                && (value[2] == 'u' || value[2] == 'U')
                && (value[3] == 'e' || value[3] == 'E')
                && value[4] == '\\0'
                ? 1 : 0;
        }

        void* javan_string_to_upper_case(const char* value) {
            if (value == NULL) {
                javan_panic("null string");
            }
            int length = (int) strlen(value);
            void* source_root = (void*) value;
            void** javan_string_to_upper_roots[] = {
                (void**) &source_root
            };
            javan_root_frame_push(javan_string_to_upper_roots, 1);
            char* result = javan_string_alloc((unsigned long) length + 1UL);
            for (int index = 0; index < length; index++) {
                unsigned char ch = ((const unsigned char*) source_root)[index];
                if (ch >= 'a' && ch <= 'z') {
                    result[index] = (char) (ch - 32);
                } else {
                    result[index] = (char) ch;
                }
            }
            result[length] = '\\0';
            javan_root_frame_pop(javan_string_to_upper_roots);
            return result;
        }

        void* javan_string_substring_java(const char* value, int begin) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            int length = javan_string_length(value);
            if (begin < 0 || begin > length) {
                javan_pending_throw("java/lang/StringIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            return javan_string_copy_utf16_range(value, begin, length);
        }

        void* javan_string_substring_range_java(const char* value, int begin, int end) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            int length = javan_string_length(value);
            if (begin < 0 || end < begin || end > length) {
                javan_pending_throw("java/lang/StringIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            return javan_string_copy_utf16_range(value, begin, end);
        }

        void* javan_string_substring(const char* value, int begin) {
            int length = javan_string_length(value);
            return javan_string_substring_range(value, begin, length);
        }

        void* javan_string_substring_range(const char* value, int begin, int end) {
            int length = javan_string_length(value);
            if (begin < 0 || end < begin || end > length) {
                javan_panic("string index out of bounds");
            }
            return javan_string_copy_utf16_range(value, begin, end);
        }
        """;
    private static final String SOURCE_STRING_ROOTING = """
        static void javan_string_unary_into(void** result, const char* value, void* (*operation)(const char*)) {
            if (result == NULL) {
                javan_panic("invalid String result");
            }
            javan_runtime_lock_enter();
            *result = operation(value);
            javan_runtime_lock_leave();
        }

        static void javan_string_int_into(void** result, const char* value, int number,
                                          void* (*operation)(const char*, int)) {
            if (result == NULL) {
                javan_panic("invalid String result");
            }
            javan_runtime_lock_enter();
            *result = operation(value, number);
            javan_runtime_lock_leave();
        }

        static void javan_string_two_ints_into(void** result, const char* value, int first, int second,
                                               void* (*operation)(const char*, int, int)) {
            if (result == NULL) {
                javan_panic("invalid String result");
            }
            javan_runtime_lock_enter();
            *result = operation(value, first, second);
            javan_runtime_lock_leave();
        }

        void javan_string_substring_java_into(void** result, const char* value, int begin) {
            javan_string_int_into(result, value, begin, javan_string_substring_java);
        }
        void javan_string_substring_range_java_into(void** result, const char* value, int begin, int end) {
            javan_string_two_ints_into(result, value, begin, end, javan_string_substring_range_java);
        }
        void javan_string_substring_into(void** result, const char* value, int begin) {
            javan_string_int_into(result, value, begin, javan_string_substring);
        }
        void javan_string_substring_range_into(void** result, const char* value, int begin, int end) {
            javan_string_two_ints_into(result, value, begin, end, javan_string_substring_range);
        }
        void javan_string_trim_into(void** result, const char* value) {
            javan_string_unary_into(result, value, javan_string_trim);
        }
        void javan_string_strip_into(void** result, const char* value) {
            javan_string_unary_into(result, value, javan_string_strip);
        }
        void javan_string_strip_leading_into(void** result, const char* value) {
            javan_string_unary_into(result, value, javan_string_strip_leading);
        }
        void javan_string_strip_trailing_into(void** result, const char* value) {
            javan_string_unary_into(result, value, javan_string_strip_trailing);
        }
        void javan_string_replace_char_java_into(void** result, const char* value, int old_ch, int new_ch) {
            javan_string_two_ints_into(result, value, old_ch, new_ch, javan_string_replace_char_java);
        }
        void javan_string_replace_char_into(void** result, const char* value, int old_ch, int new_ch) {
            javan_string_two_ints_into(result, value, old_ch, new_ch, javan_string_replace_char);
        }
        void javan_string_repeat_into(void** result, const char* value, int count) {
            javan_string_int_into(result, value, count, javan_string_repeat);
        }
        void javan_string_to_lower_case_into(void** result, const char* value) {
            javan_string_unary_into(result, value, javan_string_to_lower_case);
        }
        void javan_string_to_upper_case_into(void** result, const char* value) {
            javan_string_unary_into(result, value, javan_string_to_upper_case);
        }
        void javan_string_to_lower_case_locale_into(void** result, const char* value, void* locale) {
            if (result == NULL) {
                javan_panic("invalid String result");
            }
            javan_runtime_lock_enter();
            *result = javan_string_to_lower_case_locale(value, locale);
            javan_runtime_lock_leave();
        }

        """;
    private static final String SOURCE_COLLECTIONS_HEAD = """
        static int javan_probably_string_key(void* value) {
            if (value == NULL) {
                return 0;
            }
            const unsigned char* text = (const unsigned char*) value;
            for (int index = 0; index < 4096; index++) {
                unsigned char ch = text[index];
                if (ch == 0) {
                    return 1;
                }
                if (ch < 32 && ch != 9 && ch != 10 && ch != 13) {
                    return 0;
                }
            }
            return 0;
        }

        static int javan_runtime_class_equals(void* left, void* right) {
            javan_runtime_lock_enter();
            javan_runtime_class_state* left_state = javan_runtime_class_checked_unlocked(left);
            javan_runtime_class_state* right_state = javan_runtime_class_checked_unlocked(right);
            if (left_state->exact_type_id != right_state->exact_type_id
                || left_state->is_enum != right_state->is_enum
                || left_state->is_array != right_state->is_array
                || strcmp(left_state->binary_name, right_state->binary_name) != 0
                || left_state->assignable_count != right_state->assignable_count) {
                javan_runtime_lock_leave();
                return 0;
            }
            for (int index = 0; index < left_state->assignable_count; index++) {
                if (left_state->assignable_type_ids[index] != right_state->assignable_type_ids[index]) {
                    javan_runtime_lock_leave();
                    return 0;
                }
            }
            javan_runtime_lock_leave();
            return 1;
        }

        static int javan_value_is_string(
            void* value,
            int type_id,
            int allocation_found,
            const javan_allocation_metadata* allocation
        ) {
            if (value == NULL || type_id != 0 || value == javan_system_out() || value == javan_system_err()
                || javan_is_system_class_loader(value) != 0 || javan_builtin_enum_type(value) != NULL
                || javan_application_enum_type_id(value) != 0) {
                return 0;
            }
            if (allocation_found != 0) {
                return allocation->kind == JAVAN_HEAP_KIND_RUNTIME
                    && allocation->runtime_kind == JAVAN_RUNTIME_KIND_STRING;
            }
            return javan_probably_string_key(value);
        }

        int javan_string_equals_java(const char* left, void* right) {
            if (left == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            if (left == right) {
                return 1;
            }
            if (right == NULL) {
                return 0;
            }
            if (javan_builtin_enum_type(right) != NULL || javan_application_enum_type_id(right) != 0) {
                return 0;
            }
            javan_allocation_metadata allocation;
            if (javan_find_allocation(right, &allocation) != 0) {
                return allocation.kind == JAVAN_HEAP_KIND_RUNTIME && allocation.runtime_kind == JAVAN_RUNTIME_KIND_STRING
                    ? javan_string_equals(left, (const char*) right) : 0;
            }
            if (javan_runtime_class_registry_contains(right) != 0 || javan_registered_type_id(right) != 0) {
                return 0;
            }
            return javan_string_equals(left, (const char*) right);
        }

        int javan_object_equals(void* left, void* right) {
            if (left == right) {
                return 1;
            }
            if (left == NULL || right == NULL) {
                return 0;
            }
            int left_is_class = javan_runtime_class_registry_contains(left);
            int right_is_class = javan_runtime_class_registry_contains(right);
            if (left_is_class != 0 || right_is_class != 0) {
                return left_is_class != 0 && right_is_class != 0
                    ? javan_runtime_class_equals(left, right)
                    : 0;
            }
            int left_type = javan_registered_type_id(left);
            int right_type = javan_registered_type_id(right);
            if (left_type == right_type && left_type == JAVAN_TYPE_JAVA_LANG_INTEGER) {
                return ((javan_boxed_int*) left)->value == ((javan_boxed_int*) right)->value;
            }
            if (left_type == right_type && left_type == JAVAN_TYPE_JAVA_LANG_LONG) {
                return ((javan_boxed_long*) left)->value == ((javan_boxed_long*) right)->value;
            }
            if (left_type == right_type && left_type == JAVAN_TYPE_JAVA_LANG_FLOAT) {
                return javan_record_float_equals(
                    ((javan_boxed_float*) left)->value,
                    ((javan_boxed_float*) right)->value
                );
            }
            if (left_type == right_type && left_type == JAVAN_TYPE_JAVA_LANG_DOUBLE) {
                return javan_record_double_equals(
                    ((javan_boxed_double*) left)->value,
                    ((javan_boxed_double*) right)->value
                );
            }
            if (left_type == right_type && left_type == JAVAN_TYPE_JAVA_LANG_BOOLEAN) {
                return ((javan_boxed_boolean*) left)->value == ((javan_boxed_boolean*) right)->value;
            }
            if (left_type == right_type && left_type == JAVAN_TYPE_JAVA_LANG_BYTE) {
                return ((javan_boxed_byte*) left)->value == ((javan_boxed_byte*) right)->value;
            }
            if (left_type == right_type && left_type == JAVAN_TYPE_JAVA_LANG_SHORT) {
                return ((javan_boxed_short*) left)->value == ((javan_boxed_short*) right)->value;
            }
            if (left_type == right_type && left_type == JAVAN_TYPE_JAVA_LANG_CHARACTER) {
                return ((javan_boxed_character*) left)->value == ((javan_boxed_character*) right)->value;
            }
            javan_allocation_metadata left_allocation;
            javan_allocation_metadata right_allocation;
            int left_found = javan_find_allocation(left, &left_allocation);
            int right_found = javan_find_allocation(right, &right_allocation);
            if (javan_value_is_string(left, left_type, left_found, &left_allocation) != 0
                && javan_value_is_string(right, right_type, right_found, &right_allocation) != 0) {
                return strcmp((const char*) left, (const char*) right) == 0;
            }
            if (left_found != 0
                && right_found != 0
                && left_allocation.runtime_kind == JAVAN_RUNTIME_KIND_CLASS
                && right_allocation.runtime_kind == JAVAN_RUNTIME_KIND_CLASS) {
                return javan_runtime_class_equals(left, right);
            }
            if (left_found != 0 && right_found != 0
                && left_allocation.runtime_kind == JAVAN_RUNTIME_KIND_MAP_ENTRY
                && right_allocation.runtime_kind == JAVAN_RUNTIME_KIND_MAP_ENTRY) {
                javan_map_entry_state* first = (javan_map_entry_state*) left;
                javan_map_entry_state* second = (javan_map_entry_state*) right;
                return javan_object_equals(first->key, second->key) && javan_object_equals(first->value, second->value);
            }
            if (left_type != 0 || right_type != 0) {
                return 0;
            }
            return 0;
        }

        int javan_object_virtual_equals(void* left, void* right) {
            if (left == javan_system_out() || left == javan_system_err()
                || right == javan_system_out() || right == javan_system_err()
                || javan_is_system_class_loader(left) != 0 || javan_is_system_class_loader(right) != 0) {
                return left == right;
            }
            if (left == right || right == NULL) {
                return javan_object_equals(left, right);
            }
            const int left_type = javan_registered_type_id(left);
            if (left_type > 0) {
                return 0;
            }
            if (left_type == JAVAN_TYPE_JAVA_NIO_FILE_ATTRIBUTE_FILE_TIME
                || left_type == JAVAN_TYPE_JAVA_TIME_DURATION) {
                javan_panic("unsupported Object.equals runtime receiver");
            }
            javan_allocation_metadata allocation;
            if (javan_find_allocation(left, &allocation) != 0) {
                if (allocation.kind == JAVAN_HEAP_KIND_ARRAY
                    || allocation.runtime_kind == JAVAN_RUNTIME_KIND_PLAIN_OBJECT) {
                    return 0;
                }
                if (allocation.runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_LIST
                    || allocation.runtime_kind == JAVAN_RUNTIME_KIND_OBJECT_MAP
                    || allocation.runtime_kind == JAVAN_RUNTIME_KIND_OPTIONAL
                    || allocation.runtime_kind == JAVAN_RUNTIME_KIND_MAP_ENTRY
                    || allocation.runtime_kind == JAVAN_RUNTIME_KIND_UUID
                    || allocation.runtime_kind == JAVAN_RUNTIME_KIND_URI
                    || allocation.runtime_kind == JAVAN_RUNTIME_KIND_INET_ADDRESS
                    || allocation.runtime_kind == JAVAN_RUNTIME_KIND_INET_SOCKET_ADDRESS
                    || allocation.runtime_kind == JAVAN_RUNTIME_KIND_METHOD
                    || allocation.runtime_kind == JAVAN_RUNTIME_KIND_CONSTRUCTOR
                    || allocation.runtime_kind == JAVAN_RUNTIME_KIND_FIELD
                    || allocation.runtime_kind == JAVAN_RUNTIME_KIND_HTTP_HEADERS) {
                    javan_panic("unsupported Object.equals runtime receiver");
                }
            }
            return javan_object_equals(left, right);
        }

        void javan_register_map_custom_resolvers(
            javan_collection_equals_resolver_fn equals_resolver, javan_map_record_hash_resolver_fn hash_resolver
        ) {
            atomic_store_explicit(&javan_map_custom_equals_resolver, equals_resolver, memory_order_release);
            atomic_store_explicit(&javan_map_custom_hash_resolver, hash_resolver, memory_order_release);
        }

        void javan_register_map_record_resolvers(
            javan_collection_equals_resolver_fn equals_resolver,
            javan_map_record_hash_resolver_fn hash_resolver
        ) {
            atomic_store_explicit(&javan_map_record_equals_resolver, equals_resolver, memory_order_release);
            atomic_store_explicit(&javan_map_record_hash_resolver, hash_resolver, memory_order_release);
        }

        static int javan_map_key_hash(void* value) {
            if (value == NULL) {
                return 0;
            }
            if (javan_runtime_class_registry_contains(value) != 0) {
                return 0x4a415641;
            }
            int type_id = javan_registered_type_id(value);
            if (type_id == JAVAN_TYPE_JAVA_LANG_INTEGER) {
                return ((javan_boxed_int*) value)->value;
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_LONG) {
                return javan_record_long_hash_code(((javan_boxed_long*) value)->value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_FLOAT) {
                return javan_record_float_hash_code(((javan_boxed_float*) value)->value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_DOUBLE) {
                return javan_record_double_hash_code(((javan_boxed_double*) value)->value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_BOOLEAN) {
                return javan_record_boolean_hash_code(((javan_boxed_boolean*) value)->value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_BYTE) {
                return ((javan_boxed_byte*) value)->value;
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_SHORT) {
                return ((javan_boxed_short*) value)->value;
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_CHARACTER) {
                return ((javan_boxed_character*) value)->value;
            }
            javan_allocation_metadata allocation;
            int allocation_found = javan_find_allocation(value, &allocation);
            if (javan_value_is_string(value, type_id, allocation_found, &allocation) != 0) {
                return javan_string_hash_code((const char*) value);
            }
            if (allocation_found != 0 && allocation.runtime_kind == JAVAN_RUNTIME_KIND_CLASS) {
                return 0x4a415641;
            }
            if (allocation_found != 0 && allocation.runtime_kind == JAVAN_RUNTIME_KIND_MAP_ENTRY) {
                javan_map_entry_state* entry = (javan_map_entry_state*) value;
                return javan_map_key_hash(entry->key) ^ javan_map_key_hash(entry->value);
            }
            javan_map_record_hash_resolver_fn resolver = atomic_load_explicit(&javan_map_record_hash_resolver, memory_order_acquire);
            javan_map_record_hash_fn hash = resolver == NULL ? NULL : resolver(value);
            if (hash != NULL) return hash(value);
            return javan_record_reference_identity_hash_code(value);
        }

        int javan_record_hash_combine(int current, int component) {
            uint32_t combined = ((uint32_t) current * 31U) + (uint32_t) component;
            return (int32_t) combined;
        }

        int javan_record_boolean_hash_code(int value) {
            return value != 0 ? 1231 : 1237;
        }

        int javan_record_long_hash_code(long long value) {
            uint64_t bits = (uint64_t) value;
            return (int32_t) (uint32_t) (bits ^ (bits >> 32));
        }

        int javan_record_float_hash_code(float value) {
            uint32_t bits = 0U;
            memcpy(&bits, &value, sizeof(bits));
            if (isnan(value)) {
                bits = 0x7fc00000U;
            }
            return (int32_t) bits;
        }

        int javan_record_double_hash_code(double value) {
            uint64_t bits = 0U;
            memcpy(&bits, &value, sizeof(bits));
            if (isnan(value)) {
                bits = 0x7ff8000000000000ULL;
            }
            return (int32_t) (uint32_t) (bits ^ (bits >> 32));
        }

        int javan_record_float_equals(float left, float right) {
            if (left == right) {
                return left == 0.0f ? signbit(left) == signbit(right) : 1;
            }
            return isnan(left) && isnan(right);
        }

        int javan_record_double_equals(double left, double right) {
            if (left == right) {
                return left == 0.0 ? signbit(left) == signbit(right) : 1;
            }
            return isnan(left) && isnan(right);
        }

        int javan_record_reference_identity_equals(void* left, void* right) {
            return left == right;
        }

        int javan_record_reference_identity_hash_code(void* value) {
            if (value == NULL) {
                return 0;
            }
            uintptr_t bits = (uintptr_t) value;
            bits >>= 3;
            bits ^= bits >> 17;
            bits *= (uintptr_t) 0xed5ad4bbU;
            bits ^= bits >> 11;
            return (int32_t) (uint32_t) bits;
        }

        int javan_record_shape_exact_type(void* value, int expected_type_id) {
            if (value == NULL) {
                return 1;
            }
            int actual_type_id = javan_registered_type_id(value);
            if (actual_type_id != 0) {
                return actual_type_id == expected_type_id;
            }
            return javan_record_exact_type_resolver_value == NULL
                ? 0
                : javan_record_exact_type_resolver_value(value, expected_type_id);
        }

        static javan_object_list* javan_list_new_with_capacity(int capacity, int immutable) {
            if (capacity < 0) {
                javan_panic("negative list capacity");
            }
            javan_object_list* list = (javan_object_list*) javan_alloc(sizeof(javan_object_list));
            list->magic = JAVAN_OBJECT_LIST_MAGIC;
            list->length = 0;
            list->capacity = capacity;
            list->immutable = immutable;
            list->mod_count = 0;
            list->view_flags = 0;
            list->reserved = 0;
            list->backing = NULL;
            list->values = NULL;
            javan_update_runtime_allocation_kind((void*) list, JAVAN_RUNTIME_KIND_OBJECT_LIST);
            if (capacity > 0) {
                void** javan_list_owner_roots[] = {
                    (void**) &list
                };
                javan_root_frame_push(javan_list_owner_roots, 1);
                list->values = (void**) javan_alloc((unsigned long) capacity * sizeof(void*));
                javan_update_runtime_allocation_kind((void*) list->values, JAVAN_RUNTIME_KIND_OWNED_BUFFER);
                javan_root_frame_pop(javan_list_owner_roots);
            }
            return list;
        }

        static javan_object_list* javan_list_new_view(javan_object_list* backing, int immutable, int view_flags) {
            if (backing == NULL) {
                javan_panic("null list backing");
            }
            void** roots[] = {
                (void**) &backing
            };
            javan_root_frame_push(roots, 1);
            javan_object_list* list = (javan_object_list*) javan_alloc(sizeof(javan_object_list));
            list->magic = JAVAN_OBJECT_LIST_MAGIC;
            list->length = 0;
            list->capacity = 0;
            list->immutable = immutable;
            list->mod_count = 0;
            list->view_flags = view_flags;
            list->reserved = 0;
            list->backing = backing;
            list->values = NULL;
            javan_update_runtime_allocation_kind((void*) list, JAVAN_RUNTIME_KIND_OBJECT_LIST);
            javan_root_frame_pop(roots);
            return list;
        }

        static int javan_list_is_set(javan_object_list* list) {
            if ((list->view_flags & JAVAN_LIST_VIEW_SET) != 0) {
                return 1;
            }
            if (list->backing != NULL) {
                return javan_list_is_set(list->backing);
            }
            return 0;
        }

        static int javan_list_is_direct_set_value(void* value) {
            javan_allocation_metadata snapshot;
            if (javan_find_allocation(value, &snapshot) == 0
                || snapshot.kind != JAVAN_HEAP_KIND_RUNTIME
                || snapshot.runtime_kind != JAVAN_RUNTIME_KIND_OBJECT_LIST) {
                return 0;
            }
            return ((((javan_object_list*) value)->view_flags & JAVAN_LIST_VIEW_SET) != 0) ? 1 : 0;
        }

        static javan_object_list* javan_list_storage_owner(javan_object_list* list) {
            while (list->backing != NULL && (list->view_flags & JAVAN_LIST_VIEW_MAP) == 0) {
                list = list->backing;
            }
            return list;
        }

        void* javan_list_unmodifiable(void* value) {
            javan_object_list* list = javan_list_checked(value);
            if (list->immutable != 0 && list->backing != NULL && (list->view_flags & JAVAN_LIST_VIEW_UNMODIFIABLE) != 0) {
                return list;
            }
            return javan_list_new_view(list, 1, JAVAN_LIST_VIEW_UNMODIFIABLE);
        }

        static javan_object_list* javan_list_checked(void* value) {
            if (value == NULL) {
                javan_panic("null list");
            }
            javan_object_list* list = (javan_object_list*) value;
            if (list->magic != JAVAN_OBJECT_LIST_MAGIC) {
                javan_panic("unsupported collection object");
            }
            return list;
        }

        static javan_object_iterator* javan_iterator_checked(void* value) {
            if (value == NULL) {
                javan_panic("null iterator");
            }
            javan_object_iterator* iterator = (javan_object_iterator*) value;
            if (iterator->magic != JAVAN_OBJECT_ITERATOR_MAGIC) {
                javan_panic("unsupported iterator object");
            }
            return iterator;
        }

        static int javan_map_logical_length(javan_object_map* map);
        static int javan_map_observed_mod_count(javan_object_map* map);
        static void* javan_map_key_unchecked(javan_object_map* map, int index);
        static void* javan_map_value_unchecked(javan_object_map* map, int index);
        static int javan_map_rejects_null_query(javan_object_map* map);
        static int javan_map_has_concurrent_backing(javan_object_map* map);
        static int javan_map_find(javan_object_map* map, void* key);
        static void* javan_map_entry_alloc(void* key, void* value);

        static int javan_list_logical_length(javan_object_list* list) {
            if ((list->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                return javan_map_logical_length((javan_object_map*) list->backing);
            }
            if (list->backing != NULL) {
                return javan_list_logical_length(list->backing);
            }
            return list->length;
        }

        static int javan_list_observed_mod_count(javan_object_list* list) {
            if ((list->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                return javan_map_observed_mod_count((javan_object_map*) list->backing);
            }
            if (list->backing != NULL) {
                return javan_list_observed_mod_count(list->backing);
            }
            return list->mod_count;
        }

        static void javan_list_iterator_index_checked(javan_object_list* list, int index) {
            int length = javan_list_logical_length(list);
            if (index < 0 || index > length) {
                javan_panic("list iterator index out of bounds");
            }
        }

        static void javan_list_iterator_state_checked(javan_object_iterator* iterator) {
            if (iterator->expected_mod_count != javan_list_observed_mod_count(iterator->list)) {
                javan_panic("concurrent list modification");
            }
        }

        static void* javan_list_get_unchecked(javan_object_list* list, int index) {
            if ((list->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                javan_object_map* map = (javan_object_map*) list->backing;
                if ((list->view_flags & JAVAN_LIST_VIEW_MAP_ENTRIES) != 0) {
                    return javan_map_entry_alloc(javan_map_key_unchecked(map, index), javan_map_value_unchecked(map, index));
                }
                return (list->view_flags & JAVAN_LIST_VIEW_MAP_VALUES) != 0
                    ? javan_map_value_unchecked(map, index) : javan_map_key_unchecked(map, index);
            }
            if (list->backing != NULL) {
                return javan_list_get_unchecked(list->backing, index);
            }
            return list->values[index];
        }

        """;
    private static final String SOURCE_RECORD_SHAPES = """
        static void javan_record_shape_mismatch(void) {
            javan_panic("record generic value does not match declared shape");
        }

        static int javan_record_shape_union_matches(void* value, const char* shape) {
            const char* cursor = shape + 1;
            int previous_type_id = 0;
            int matched = value == NULL ? 1 : 0;
            while (*cursor != '\\0') {
                if (*cursor < '1' || *cursor > '9') {
                    javan_panic("invalid generated record shape");
                }
                int type_id = 0;
                while (*cursor >= '0' && *cursor <= '9') {
                    int digit = *cursor - '0';
                    if (type_id > (INT_MAX - digit) / 10) {
                        javan_panic("invalid generated record shape");
                    }
                    type_id = (type_id * 10) + digit;
                    cursor++;
                }
                if (*cursor != ';' || type_id <= previous_type_id) {
                    javan_panic("invalid generated record shape");
                }
                if (matched == 0 && javan_record_shape_exact_type(value, type_id) != 0) {
                    matched = 1;
                }
                previous_type_id = type_id;
                cursor++;
            }
            if (previous_type_id == 0) {
                javan_panic("invalid generated record shape");
            }
            return matched;
        }

        static int javan_record_shape_type_id(const char* shape) {
            int index = 1;
            int sign = 1;
            int value = 0;
            if (shape[index] == '-') {
                sign = -1;
                index++;
            }
            int digit_count = 0;
            while (shape[index] >= '0' && shape[index] <= '9') {
                value = (value * 10) + (shape[index] - '0');
                index++;
                digit_count++;
            }
            if (digit_count == 0 || shape[index] != ';' || shape[index + 1] != '\\0') {
                javan_panic("invalid generated record shape");
            }
            return sign * value;
        }

        static const char* javan_record_shape_array_name(const char* shape) {
            int index = 1;
            int length = 0;
            int digit_count = 0;
            while (shape[index] >= '0' && shape[index] <= '9') {
                length = (length * 10) + (shape[index] - '0');
                index++;
                digit_count++;
            }
            if (digit_count == 0 || shape[index] != ':') {
                javan_panic("invalid generated record shape");
            }
            const char* name = shape + index + 1;
            if ((int) strlen(name) != length) {
                javan_panic("invalid generated record shape");
            }
            return name;
        }

        static int javan_record_shape_array_assignable(void* value, const char* expected_name) {
            void* value_root = value;
            void* expected_class = NULL;
            void* actual_class = NULL;
            void** roots[] = {
                (void**) &value_root,
                (void**) &expected_class,
                (void**) &actual_class
            };
            javan_root_frame_push(roots, 3);
            expected_class = javan_runtime_class_from_binary_name(expected_name);
            actual_class = javan_object_get_class(value_root);
            int result = javan_class_is_assignable_from(expected_class, actual_class);
            javan_root_frame_pop(roots);
            return result;
        }

        static int javan_record_boxed_equals(void* left, void* right, int type_id) {
            if (type_id == JAVAN_TYPE_JAVA_LANG_INTEGER) {
                return ((javan_boxed_int*) left)->value == ((javan_boxed_int*) right)->value;
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_LONG) {
                return ((javan_boxed_long*) left)->value == ((javan_boxed_long*) right)->value;
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_FLOAT) {
                return javan_record_float_equals(
                    ((javan_boxed_float*) left)->value,
                    ((javan_boxed_float*) right)->value
                );
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_DOUBLE) {
                return javan_record_double_equals(
                    ((javan_boxed_double*) left)->value,
                    ((javan_boxed_double*) right)->value
                );
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_BOOLEAN) {
                return ((javan_boxed_boolean*) left)->value == ((javan_boxed_boolean*) right)->value;
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_BYTE) {
                return ((javan_boxed_byte*) left)->value == ((javan_boxed_byte*) right)->value;
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_SHORT) {
                return ((javan_boxed_short*) left)->value == ((javan_boxed_short*) right)->value;
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_CHARACTER) {
                return ((javan_boxed_character*) left)->value == ((javan_boxed_character*) right)->value;
            }
            javan_panic("invalid generated record shape");
            return 0;
        }

        static int javan_record_boxed_hash_code(void* value, int type_id) {
            if (type_id == JAVAN_TYPE_JAVA_LANG_INTEGER) return ((javan_boxed_int*) value)->value;
            if (type_id == JAVAN_TYPE_JAVA_LANG_LONG) {
                return javan_record_long_hash_code(((javan_boxed_long*) value)->value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_FLOAT) {
                return javan_record_float_hash_code(((javan_boxed_float*) value)->value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_DOUBLE) {
                return javan_record_double_hash_code(((javan_boxed_double*) value)->value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_BOOLEAN) {
                return javan_record_boolean_hash_code(((javan_boxed_boolean*) value)->value);
            }
            if (type_id == JAVAN_TYPE_JAVA_LANG_BYTE) return ((javan_boxed_byte*) value)->value;
            if (type_id == JAVAN_TYPE_JAVA_LANG_SHORT) return ((javan_boxed_short*) value)->value;
            if (type_id == JAVAN_TYPE_JAVA_LANG_CHARACTER) return ((javan_boxed_character*) value)->value;
            javan_panic("invalid generated record shape");
            return 0;
        }

        void javan_record_shape_validate(void* value, const char* shape) {
            if (shape == NULL || shape[0] == '\\0') {
                javan_panic("invalid generated record shape");
            }
            if (shape[0] == 's') {
                if (shape[1] != '\\0') {
                    javan_panic("invalid generated record shape");
                }
                if (value == NULL) {
                    return;
                }
                javan_allocation_metadata snapshot;
                int found = javan_find_allocation(value, &snapshot);
                if (javan_runtime_class_registry_contains(value) != 0
                    || javan_registered_type_id(value) != 0
                    || (found != 0 && snapshot.runtime_kind != JAVAN_RUNTIME_KIND_STRING)
                    || (found == 0 && javan_probably_string_key(value) == 0)) {
                    javan_record_shape_mismatch();
                }
                return;
            }
            if (shape[0] == 'b') {
                int expected_type_id = javan_record_shape_type_id(shape);
                if (value != NULL && javan_registered_type_id(value) != expected_type_id) {
                    javan_record_shape_mismatch();
                }
                return;
            }
            if (shape[0] == 'o' || shape[0] == 'e') {
                int expected_type_id = javan_record_shape_type_id(shape);
                if (value != NULL && javan_record_shape_exact_type(value, expected_type_id) == 0) {
                    javan_record_shape_mismatch();
                }
                return;
            }
            if (shape[0] == 'p') {
                if (javan_record_shape_union_matches(value, shape) == 0) {
                    javan_record_shape_mismatch();
                }
                return;
            }
            if (shape[0] == 'a') {
                const char* expected_name = javan_record_shape_array_name(shape);
                if (value == NULL) {
                    return;
                }
                javan_allocation_metadata snapshot;
                if (javan_find_allocation(value, &snapshot) == 0
                    || snapshot.kind != JAVAN_HEAP_KIND_ARRAY
                    || snapshot.array_class_name == NULL
                    || javan_record_shape_array_assignable(value, expected_name) == 0) {
                    javan_record_shape_mismatch();
                }
                return;
            }
            if (shape[0] == 'm') {
                if (shape[1] != '\\0') {
                    javan_panic("invalid generated record shape");
                }
                if (value == NULL) {
                    return;
                }
                javan_runtime_lock_enter();
                javan_allocation_metadata snapshot;
                if (javan_find_allocation(value, &snapshot) == 0
                    || snapshot.runtime_kind != JAVAN_RUNTIME_KIND_OBJECT_MAP) {
                    javan_record_shape_mismatch();
                }
                javan_object_map* map = (javan_object_map*) value;
                if (map->magic != JAVAN_OBJECT_MAP_MAGIC) {
                    javan_record_shape_mismatch();
                }
                int length = javan_map_logical_length(map);
                for (int index = 0; index < length; index++) {
                    javan_record_shape_validate(javan_map_key_unchecked(map, index), "s");
                    javan_record_shape_validate(javan_map_value_unchecked(map, index), "s");
                }
                javan_runtime_lock_leave();
                return;
            }
            if (shape[0] == 'l') {
                if (shape[1] == '\\0') {
                    javan_panic("invalid generated record shape");
                }
                if (value == NULL) {
                    return;
                }
                javan_allocation_metadata snapshot;
                if (javan_find_allocation(value, &snapshot) == 0
                    || snapshot.runtime_kind != JAVAN_RUNTIME_KIND_OBJECT_LIST) {
                    javan_record_shape_mismatch();
                }
                javan_object_list* list = (javan_object_list*) value;
                if (list->magic != JAVAN_OBJECT_LIST_MAGIC) {
                    javan_record_shape_mismatch();
                }
                int length = javan_list_logical_length(list);
                for (int index = 0; index < length; index++) {
                    javan_record_shape_validate(javan_list_get_unchecked(list, index), shape + 1);
                }
                return;
            }
            javan_panic("invalid generated record shape");
        }

        int javan_record_shape_equals_prevalidated(void* left, void* right, const char* shape) {
            if (left == right) {
                return 1;
            }
            if (left == NULL || right == NULL) {
                return 0;
            }
            if (shape[0] == 'a') {
                return 0;
            }
            if (shape[0] == 'e') {
                return left == right;
            }
            if (shape[0] == 's') {
                return strcmp((const char*) left, (const char*) right) == 0;
            }
            if (shape[0] == 'b') {
                return javan_record_boxed_equals(left, right, javan_record_shape_type_id(shape));
            }
            if (shape[0] == 'o' || shape[0] == 'p') {
                return javan_record_object_equals_resolver_value == NULL
                    ? javan_record_reference_identity_equals(left, right)
                    : javan_record_object_equals_resolver_value(left, right);
            }
            if (shape[0] == 'm') {
                javan_runtime_lock_enter();
                javan_object_map* left_map = (javan_object_map*) left;
                javan_object_map* right_map = (javan_object_map*) right;
                int length = javan_map_logical_length(left_map);
                if (length != javan_map_logical_length(right_map)) {
                    javan_runtime_lock_leave();
                    return 0;
                }
                for (int index = 0; index < length; index++) {
                    void* key = javan_map_key_unchecked(left_map, index);
                    int matched = 0;
                    for (int candidate = 0; candidate < length; candidate++) {
                        if (javan_record_shape_equals_prevalidated(
                            key,
                            javan_map_key_unchecked(right_map, candidate),
                            "s"
                        ) != 0) {
                            if (javan_record_shape_equals_prevalidated(
                                javan_map_value_unchecked(left_map, index),
                                javan_map_value_unchecked(right_map, candidate),
                                "s"
                            ) == 0) {
                                javan_runtime_lock_leave();
                                return 0;
                            }
                            matched = 1;
                            break;
                        }
                    }
                    if (matched == 0) {
                        javan_runtime_lock_leave();
                        return 0;
                    }
                }
                javan_runtime_lock_leave();
                return 1;
            }
            if (shape[0] != 'l') {
                javan_panic("invalid generated record shape");
                return 0;
            }
            javan_object_list* left_list = (javan_object_list*) left;
            javan_object_list* right_list = (javan_object_list*) right;
            int length = javan_list_logical_length(left_list);
            if (length != javan_list_logical_length(right_list)) {
                return 0;
            }
            for (int index = 0; index < length; index++) {
                if (javan_record_shape_equals_prevalidated(
                    javan_list_get_unchecked(left_list, index),
                    javan_list_get_unchecked(right_list, index),
                    shape + 1
                ) == 0) {
                    return 0;
                }
            }
            return 1;
        }

        int javan_record_shape_equals(void* left, void* right, const char* shape) {
            javan_record_shape_validate(left, shape);
            javan_record_shape_validate(right, shape);
            return javan_record_shape_equals_prevalidated(left, right, shape);
        }

        static int javan_record_shape_hash_code_valid(void* value, const char* shape) {
            if (value == NULL) {
                return 0;
            }
            if (shape[0] == 'a') {
                return javan_record_reference_identity_hash_code(value);
            }
            if (shape[0] == 'e') {
                return javan_record_reference_identity_hash_code(value);
            }
            if (shape[0] == 's') {
                return javan_string_hash_code((const char*) value);
            }
            if (shape[0] == 'b') {
                return javan_record_boxed_hash_code(value, javan_record_shape_type_id(shape));
            }
            if (shape[0] == 'o' || shape[0] == 'p') {
                return javan_record_object_hash_code_resolver_value == NULL
                    ? javan_record_reference_identity_hash_code(value)
                    : javan_record_object_hash_code_resolver_value(value);
            }
            if (shape[0] == 'm') {
                javan_runtime_lock_enter();
                javan_object_map* map = (javan_object_map*) value;
                uint32_t hash = 0U;
                int length = javan_map_logical_length(map);
                for (int index = 0; index < length; index++) {
                    void* key = javan_map_key_unchecked(map, index);
                    void* entry_value = javan_map_value_unchecked(map, index);
                    int key_hash = key == NULL ? 0 : javan_string_hash_code((const char*) key);
                    int value_hash = entry_value == NULL ? 0 : javan_string_hash_code((const char*) entry_value);
                    hash = hash + ((uint32_t) key_hash ^ (uint32_t) value_hash);
                }
                javan_runtime_lock_leave();
                return (int32_t) hash;
            }
            if (shape[0] != 'l') {
                javan_panic("invalid generated record shape");
                return 0;
            }
            javan_object_list* list = (javan_object_list*) value;
            uint32_t hash = 1U;
            int length = javan_list_logical_length(list);
            for (int index = 0; index < length; index++) {
                hash = (hash * 31U) + (uint32_t) javan_record_shape_hash_code_valid(
                    javan_list_get_unchecked(list, index),
                    shape + 1
                );
            }
            return (int32_t) hash;
        }

        int javan_record_shape_hash_code(void* value, const char* shape) {
            javan_record_shape_validate(value, shape);
            return javan_record_shape_hash_code_valid(value, shape);
        }

        """;
    private static final String SOURCE_COLLECTIONS_HEAD_CONTINUED = """
        static void javan_list_mutable_checked(javan_object_list* list) {
            if (list->immutable != 0) {
                javan_panic("unsupported operation on immutable list");
            }
            if ((javan_list_storage_owner(list)->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                javan_panic("unsupported operation on map-backed collection");
            }
        }

        static void javan_list_bounds_checked(javan_object_list* list, int index) {
            int length = javan_list_logical_length(list);
            if (index < 0 || index >= length) {
                javan_panic("list index out of bounds");
            }
        }

        static void javan_list_ensure_capacity(javan_object_list* list, int required) {
            if (required <= list->capacity) {
                return;
            }
            int next_capacity = list->capacity <= 0 ? 4 : list->capacity;
            while (next_capacity < required) {
                if (next_capacity > INT_MAX / 2) {
                    next_capacity = INT_MAX;
                    break;
                }
                next_capacity *= 2;
            }
            int created_buffer = list->values == NULL;
            void** javan_list_growth_roots[] = {
                (void**) &list
            };
            javan_root_frame_push(javan_list_growth_roots, 1);
            void** next = (void**) javan_realloc_owned_buffer(list->values, (unsigned long) next_capacity * sizeof(void*));
            list->values = next;
            if (created_buffer != 0) {
                javan_update_runtime_allocation_kind((void*) next, JAVAN_RUNTIME_KIND_OWNED_BUFFER);
            } else {
                javan_heap_maybe_validate();
            }
            if (next == NULL) {
                javan_panic("out of memory");
            }
            if (next_capacity > list->capacity) {
                memset(next + list->capacity, 0, (unsigned long) (next_capacity - list->capacity) * sizeof(void*));
            }
            list->capacity = next_capacity;
            javan_root_frame_pop(javan_list_growth_roots);
        }

        static void javan_list_append_raw(javan_object_list* list, void* value) {
            javan_runtime_lock_enter();
            void* value_root = value;
            void** javan_list_append_roots[] = {
                (void**) &list,
                (void**) &value_root
            };
            javan_root_frame_push(javan_list_append_roots, 2);
            javan_list_ensure_capacity(list, list->length + 1);
            list->values[list->length] = value_root;
            list->length++;
            javan_root_frame_pop(javan_list_append_roots);
            javan_runtime_lock_leave();
        }

        void* javan_arraylist_new(void) {
            return javan_list_new_with_capacity(0, 0);
        }

        static javan_service_loader* javan_service_loader_checked(void* value) {
            javan_allocation_metadata snapshot;
            if (value == NULL || javan_find_allocation(value, &snapshot) == 0
                || snapshot.runtime_kind != JAVAN_RUNTIME_KIND_SERVICE_LOADER) {
                javan_panic("invalid service loader");
            }
            javan_service_loader* loader = (javan_service_loader*) value;
            if (loader->magic != JAVAN_SERVICE_LOADER_MAGIC || loader->resolver == NULL) {
                javan_panic("invalid service loader");
            }
            return loader;
        }

        void* javan_service_loader_new(
            void* service,
            javan_service_provider_resolver resolver,
            javan_service_provider_counter counter
        ) {
            if (resolver == NULL || counter == NULL) {
                javan_panic("missing service provider resolver");
            }
            int service_type_id = javan_class_exact_type_id(service);
            void* result = NULL;
            javan_alloc_rooted(sizeof(javan_service_loader), &result);
            javan_service_loader* loader = (javan_service_loader*) result;
            void** roots[] = { &result };
            javan_root_frame_push(roots, 1);
            loader->magic = JAVAN_SERVICE_LOADER_MAGIC;
            loader->service_type_id = service_type_id;
            loader->provider_count = counter(loader->service_type_id);
            loader->providers = javan_arraylist_new();
            loader->resolver = resolver;
            javan_update_runtime_allocation_kind(result, JAVAN_RUNTIME_KIND_SERVICE_LOADER);
            javan_root_frame_pop(roots);
            return result;
        }

        static void* javan_service_loader_provider(javan_service_loader* loader, int index) {
            if (index < 0 || index >= loader->provider_count) {
                javan_pending_throw(
                    "java/util/NoSuchElementException",
                    javan_string_from("service iterator exhausted"),
                    NULL,
                    NULL,
                    NULL,
                    -1,
                    -1,
                    NULL
                );
                return NULL;
            }
            while (javan_list_size(loader->providers) <= index) {
                int provider_index = javan_list_size(loader->providers);
                void* provider = loader->resolver(loader->service_type_id, provider_index);
                if (provider == NULL) {
                    if (javan_pending_has() != 0) {
                        void** roots[] = { &provider };
                        javan_root_frame_push(roots, 1);
                        javan_pending_catch_into(&provider);
                        javan_pending_throw_with_cause("java/util/ServiceConfigurationError",
                            (void*) "service provider failed", provider);
                        javan_root_frame_pop(roots);
                        return NULL;
                    }
                    javan_panic("service provider returned null");
                }
                javan_arraylist_add(loader->providers, provider);
            }
            return javan_list_get(loader->providers, index);
        }

        void* javan_service_loader_iterator(void* value) {
            javan_service_loader* loader = javan_service_loader_checked(value);
            void* result = NULL;
            void** roots[] = { (void**) &loader, &result };
            javan_root_frame_push(roots, 2);
            javan_alloc_rooted(sizeof(javan_service_iterator), &result);
            javan_service_iterator* iterator = (javan_service_iterator*) result;
            iterator->magic = JAVAN_SERVICE_ITERATOR_MAGIC;
            iterator->index = 0;
            iterator->loader = loader;
            javan_update_runtime_allocation_kind(result, JAVAN_RUNTIME_KIND_SERVICE_ITERATOR);
            javan_root_frame_pop(roots);
            return result;
        }

        void* javan_service_loader_find_first(void* value) {
            javan_service_loader* loader = javan_service_loader_checked(value);
            if (loader->provider_count == 0) {
                return javan_optional_empty();
            }
            void* provider = javan_service_loader_provider(loader, 0);
            return javan_pending_has() == 0 ? javan_optional_of(provider) : NULL;
        }

        void javan_service_loader_reload(void* value) {
            javan_service_loader* loader = javan_service_loader_checked(value);
            void** roots[] = { (void**) &loader };
            javan_root_frame_push(roots, 1);
            loader->providers = javan_arraylist_new();
            javan_root_frame_pop(roots);
        }

        static javan_service_iterator* javan_service_iterator_or_null(void* value) {
            javan_allocation_metadata snapshot;
            if (value == NULL || javan_find_allocation(value, &snapshot) == 0
                || snapshot.runtime_kind != JAVAN_RUNTIME_KIND_SERVICE_ITERATOR) {
                return NULL;
            }
            javan_service_iterator* iterator = (javan_service_iterator*) value;
            if (iterator->magic != JAVAN_SERVICE_ITERATOR_MAGIC || iterator->loader == NULL) {
                javan_panic("invalid service iterator");
            }
            return iterator;
        }

        static int javan_arraylist_add_prechecked(javan_object_list* list, void* element) {
            javan_list_append_raw(list, element);
            list->mod_count++;
            return 1;
        }

        int javan_arraylist_add(void* value, void* element) {
            javan_object_list* list = javan_list_checked(value);
            javan_list_mutable_checked(list);
            return javan_arraylist_add_prechecked(list, element);
        }

        int javan_collection_add(void* value, void* element) {
            javan_object_list* list = javan_list_checked(value);
            if (javan_list_is_set(list) != 0) {
                return javan_set_add(value, element);
            }
            return javan_arraylist_add(value, element);
        }

        int javan_collection_add_java(void* value, void* element) {
            javan_object_list* list = javan_list_checked(value);
            if ((javan_list_storage_owner(list)->view_flags & JAVAN_LIST_VIEW_MAP) != 0 || list->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            if (javan_list_is_set(list) != 0) {
                if (javan_list_contains_java(value, element) != 0 || javan_pending_has() != 0) {
                    return 0;
                }
                javan_list_append_raw(list, element);
                list->mod_count++;
                return 1;
            }
            return javan_arraylist_add_prechecked(list, element);
        }

        void javan_arraylist_add_at(void* value, int index, void* element) {
            javan_object_list* list = javan_list_checked(value);
            javan_list_mutable_checked(list);
            if (index < 0 || index > list->length) {
                javan_panic("list index out of bounds");
            }
            void* element_root = element;
            void** javan_list_insert_roots[] = {
                (void**) &list,
                (void**) &element_root
            };
            javan_root_frame_push(javan_list_insert_roots, 2);
            javan_list_ensure_capacity(list, list->length + 1);
            if (index < list->length) {
                memmove(list->values + index + 1, list->values + index, (unsigned long) (list->length - index) * sizeof(void*));
            }
            list->values[index] = element_root;
            list->length++;
            javan_root_frame_pop(javan_list_insert_roots);
            list->mod_count++;
        }

        void javan_arraylist_add_at_java(void* value, int index, void* element) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return;
            }
            javan_runtime_lock_enter();
            javan_object_list* list = javan_list_checked(value);
            if (list->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
            } else if (index < 0 || index > javan_list_logical_length(list)) {
                javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
            } else {
                javan_arraylist_add_at(list, index, element);
            }
            javan_runtime_lock_leave();
        }

        int javan_arraylist_add_all_at(void* value, int index, void* collection) {
            javan_object_list* list = javan_list_checked(value);
            javan_object_list* source = javan_list_checked(collection);
            javan_list_mutable_checked(list);
            if (index < 0 || index > list->length) {
                javan_panic("list index out of bounds");
            }
            int copied = javan_list_logical_length(source);
            if (copied == 0) {
                return 0;
            }
            javan_object_list* source_backing = javan_list_storage_owner(source);
            void* snapshot = NULL;
            void** javan_list_add_all_at_roots[] = {
                (void**) &list,
                (void**) &source,
                &snapshot
            };
            javan_root_frame_push(javan_list_add_all_at_roots, 3);
            if (source_backing == list || (source_backing->view_flags & JAVAN_LIST_VIEW_MAP_ENTRIES) != 0) {
                snapshot = javan_object_array_new(copied, "[Ljava.lang.Object;");
                javan_object_array* snapshot_array = (javan_object_array*) snapshot;
                for (int source_index = 0; source_index < copied; source_index++) {
                    snapshot_array->values[source_index] = javan_list_get_unchecked(source, source_index);
                }
            }
            javan_list_ensure_capacity(list, list->length + copied);
            if (index < list->length) {
                memmove(
                    list->values + index + copied,
                    list->values + index,
                    (unsigned long) (list->length - index) * sizeof(void*)
                );
            }
            for (int source_index = 0; source_index < copied; source_index++) {
                list->values[index + source_index] = snapshot != NULL
                    ? ((javan_object_array*) snapshot)->values[source_index]
                    : javan_list_get_unchecked(source, source_index);
            }
            list->length += copied;
            javan_root_frame_pop(javan_list_add_all_at_roots);
            list->mod_count++;
            return 1;
        }

        int javan_arraylist_add_all_at_java(void* value, int index, void* collection) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_runtime_lock_enter();
            javan_object_list* list = javan_list_checked(value);
            int result = 0;
            if ((list->view_flags & (JAVAN_LIST_EMPTY_COLLECTION | JAVAN_LIST_SINGLETON_COLLECTION)) != 0) {
                if (index < 0 || index > javan_list_logical_length(list)) {
                    javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else if (collection == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else if (javan_list_logical_length(javan_list_checked(collection)) != 0) {
                    javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                }
            } else if (list->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
            } else if (index < 0 || index > javan_list_logical_length(list)) {
                javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
            } else if (collection == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
            } else {
                javan_object_list* source = javan_list_checked(collection);
                int copied = javan_list_logical_length(source);
                if (copied > INT_MAX - list->length) {
                    javan_pending_throw("java/lang/OutOfMemoryError", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else {
                    result = javan_arraylist_add_all_at(list, index, source);
                }
            }
            javan_runtime_lock_leave();
            return result;
        }

        int javan_arraylist_add_all(void* value, void* collection) {
            javan_object_list* list = javan_list_checked(value);
            return javan_arraylist_add_all_at(list, list->length, collection);
        }

        int javan_arraylist_add_all_java(void* value, void* collection) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_runtime_lock_enter();
            javan_object_list* list = javan_list_checked(value);
            int result = javan_arraylist_add_all_at_java(list, javan_list_logical_length(list), collection);
            javan_runtime_lock_leave();
            return result;
        }

        int javan_collection_add_all(void* value, void* collection) {
            javan_object_list* list = javan_list_checked(value);
            if (javan_list_is_set(list) != 0) {
                return javan_hashset_add_all(value, collection);
            }
            return javan_arraylist_add_all(value, collection);
        }

        int javan_collection_add_all_java(void* value, void* collection) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_runtime_lock_enter();
            javan_object_list* target = javan_list_checked(value);
            javan_object_list* owner = javan_list_storage_owner(target);
            int result;
            if ((owner->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                javan_object_map* map = (javan_object_map*) owner->backing;
                result = 0;
                if (target->immutable != 0 || (map->view_flags & JAVAN_MAP_VIEW_UNMODIFIABLE) != 0) {
                    javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else if (collection == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else if (javan_list_logical_length(javan_list_checked(collection)) != 0) {
                    javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                }
            } else if (javan_list_is_set(target) != 0) {
                result = javan_hashset_add_all_java(value, collection);
            } else {
                result = javan_arraylist_add_all_java(value, collection);
            }
            javan_runtime_lock_leave();
            return result;
        }

        static void javan_arraylist_add_endpoint_java(void* value, void* element, int last) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return;
            }
            javan_runtime_lock_enter();
            javan_object_list* list = javan_list_checked(value);
            if (list->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            if (last) {
                javan_arraylist_add_prechecked(list, element);
            } else {
                javan_arraylist_add_at(list, 0, element);
            }
            javan_runtime_lock_leave();
        }

        void javan_arraylist_add_first_java(void* value, void* element) {
            javan_arraylist_add_endpoint_java(value, element, 0);
        }

        void javan_arraylist_add_last_java(void* value, void* element) {
            javan_arraylist_add_endpoint_java(value, element, 1);
        }

        void* javan_arraylist_set(void* value, int index, void* element) {
            javan_object_list* list = javan_list_checked(value);
            javan_list_mutable_checked(list);
            javan_list_bounds_checked(list, index);
            void* previous = list->values[index];
            list->values[index] = element;
            return previous;
        }

        void* javan_arraylist_set_java(void* value, int index, void* element) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            javan_object_list* list = javan_list_checked(value);
            if (list->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            if (index < 0 || index >= javan_list_logical_length(list)) {
                javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            void* previous = list->values[index];
            list->values[index] = element;
            return previous;
        }

        void* javan_arraylist_remove_at(void* value, int index) {
            javan_object_list* list = javan_list_checked(value);
            javan_list_mutable_checked(list);
            javan_list_bounds_checked(list, index);
            void* previous = list->values[index];
            if (index + 1 < list->length) {
                memmove(list->values + index, list->values + index + 1, (unsigned long) (list->length - index - 1) * sizeof(void*));
            }
            list->length--;
            list->values[list->length] = NULL;
            list->mod_count++;
            return previous;
        }

        void* javan_arraylist_remove_at_java(void* value, int index) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            javan_object_list* list = javan_list_checked(value);
            if (list->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            if (index < 0 || index >= javan_list_logical_length(list)) {
                javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            return javan_arraylist_remove_at(list, index);
        }

        static void* javan_arraylist_remove_endpoint_java(void* value, int last) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            javan_object_list* list = javan_list_checked(value);
            int length = javan_list_logical_length(list);
            if (list->immutable != 0 && list->backing == NULL
                && (list->view_flags & JAVAN_LIST_EMPTY_COLLECTION) == 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            if (length == 0) {
                javan_pending_throw("java/util/NoSuchElementException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            if (list->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            return javan_arraylist_remove_at(list, last ? length - 1 : 0);
        }

        void* javan_arraylist_remove_first_java(void* value) {
            return javan_arraylist_remove_endpoint_java(value, 0);
        }

        void* javan_arraylist_remove_last_java(void* value) {
            return javan_arraylist_remove_endpoint_java(value, 1);
        }

        void* javan_collections_empty_list(void) {
            javan_object_list* list = javan_list_new_with_capacity(0, 1);
            list->view_flags = JAVAN_LIST_EMPTY_COLLECTION;
            return list;
        }

        static void* javan_list_from_values(void** values, int count, int reject_null_search) {
            void** roots[count > 0 ? count : 1];
            for (int index = 0; index < count; index++) {
                roots[index] = &values[index];
            }
            if (count > 0) {
                javan_root_frame_push(roots, count);
            }
            javan_object_list* list = javan_list_new_with_capacity(count, 1);
            if (reject_null_search != 0) {
                list->view_flags |= JAVAN_LIST_REJECT_NULL_SEARCH;
            }
            for (int index = 0; index < count; index++) {
                javan_list_append_raw(list, values[index]);
            }
            if (count > 0) {
                javan_root_frame_pop(roots);
            }
            return list;
        }

        void* javan_list_of(int count, ...) {
            if (count < 0) {
                javan_panic("negative list size");
            }
            void* values[count > 0 ? count : 1];
            va_list arguments;
            va_start(arguments, count);
            for (int index = 0; index < count; index++) {
                values[index] = va_arg(arguments, void*);
            }
            va_end(arguments);
            javan_object_list* list = (javan_object_list*) javan_list_from_values(values, count, 0);
            if (count == 1) {
                list->view_flags |= JAVAN_LIST_SINGLETON_COLLECTION;
            }
            return list;
        }

        void* javan_list_of_java(int count, ...) {
            if (count < 0) {
                javan_panic("negative list size");
            }
            void* values[count > 0 ? count : 1];
            va_list arguments;
            va_start(arguments, count);
            for (int index = 0; index < count; index++) {
                values[index] = va_arg(arguments, void*);
            }
            va_end(arguments);
            for (int index = 0; index < count; index++) {
                if (values[index] == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    return NULL;
                }
            }
            return javan_list_from_values(values, count, 1);
        }

        void* javan_list_of_array(void* array) {
            if (array == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            javan_array_header* header = javan_array_checked(array);
            javan_array_kind_checked(header, JAVAN_ARRAY_KIND_OBJECT);
            javan_object_array* values = (javan_object_array*) header;
            void** javan_list_array_roots[] = {
                (void**) &values
            };
            javan_root_frame_push(javan_list_array_roots, 1);
            for (int index = 0; index < values->length; index++) {
                if (values->values[index] == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    javan_root_frame_pop(javan_list_array_roots);
                    return NULL;
                }
            }
            javan_object_list* list = javan_list_new_with_capacity(values->length, 1);
            list->view_flags |= JAVAN_LIST_REJECT_NULL_SEARCH;
            for (int index = 0; index < values->length; index++) {
                javan_list_append_raw(list, values->values[index]);
            }
            javan_root_frame_pop(javan_list_array_roots);
            return list;
        }

        void* javan_list_copy_of(void* collection) {
            if (collection == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            javan_object_list* source = javan_list_checked(collection);
            int map_view = (javan_list_storage_owner(source)->view_flags & JAVAN_LIST_VIEW_MAP) != 0;
            if (map_view) javan_runtime_lock_enter();
            javan_object_list* list = NULL;
            void** javan_list_copy_roots[] = {
                (void**) &source,
                (void**) &list
            };
            javan_root_frame_push(javan_list_copy_roots, 2);
            int length = javan_list_logical_length(source);
            list = javan_list_new_with_capacity(length, 1);
            list->view_flags |= JAVAN_LIST_REJECT_NULL_SEARCH;
            for (int index = 0; index < length; index++) {
                void* element = javan_list_get_unchecked(source, index);
                if (element == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    javan_root_frame_pop(javan_list_copy_roots);
                    if (map_view) javan_runtime_lock_leave();
                    return NULL;
                }
                javan_list_append_raw(list, element);
            }
            javan_root_frame_pop(javan_list_copy_roots);
            if (map_view) javan_runtime_lock_leave();
            return list;
        }

        void* javan_list_to_array(void* value) {
            javan_object_list* source = javan_list_checked(value);
            int map_view = (javan_list_storage_owner(source)->view_flags & JAVAN_LIST_VIEW_MAP) != 0;
            if (map_view) javan_runtime_lock_enter();
            void* array = NULL;
            void** javan_list_to_array_roots[] = {
                (void**) &source,
                &array
            };
            javan_root_frame_push(javan_list_to_array_roots, 2);
            int length = javan_list_logical_length(source);
            array = javan_object_array_new(length, "[Ljava.lang.Object;");
            for (int index = 0; index < length; index++) {
                javan_object_array_set(array, index, javan_list_get_unchecked(source, index));
            }
            javan_root_frame_pop(javan_list_to_array_roots);
            if (map_view) javan_runtime_lock_leave();
            return array;
        }

        int javan_list_size(void* value) {
            javan_object_list* list = javan_list_checked(value);
            if ((javan_list_storage_owner(list)->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                javan_runtime_lock_enter();
                int length = javan_list_logical_length(list);
                javan_runtime_lock_leave();
                return length;
            }
            return javan_list_logical_length(list);
        }

        int javan_list_is_empty(void* value) {
            return javan_list_size(value) == 0;
        }

        static int javan_map_key_view_query_supported(void* key) {
            if (key == NULL || javan_runtime_class_registry_contains(key) != 0) return 1;
            int type_id = javan_registered_type_id(key);
            if (type_id == JAVAN_TYPE_JAVA_LANG_INTEGER || type_id == JAVAN_TYPE_JAVA_LANG_LONG
                || type_id == JAVAN_TYPE_JAVA_LANG_FLOAT || type_id == JAVAN_TYPE_JAVA_LANG_DOUBLE
                || type_id == JAVAN_TYPE_JAVA_LANG_BOOLEAN || type_id == JAVAN_TYPE_JAVA_LANG_BYTE
                || type_id == JAVAN_TYPE_JAVA_LANG_SHORT || type_id == JAVAN_TYPE_JAVA_LANG_CHARACTER) return 1;
            javan_allocation_metadata allocation;
            int found = javan_find_allocation(key, &allocation);
            if (javan_value_is_string(key, type_id, found, &allocation) != 0) return 1;
            if (found != 0 && allocation.runtime_kind == JAVAN_RUNTIME_KIND_CLASS) return 1;
            return javan_application_enum_type_id(key) != 0;
        }

        static int javan_map_view_check_query(int flags, void* element) {
            const char* unsupported;
            if ((flags & JAVAN_LIST_VIEW_MAP_ENTRIES) != 0) {
                if (javan_object_builtin_instance_of(element, JAVAN_BUILTIN_INSTANCEOF_MAP_ENTRY)) {
                    javan_map_entry_state* entry = (javan_map_entry_state*) element;
                    if (javan_map_key_view_query_supported(entry->key) && javan_map_key_view_query_supported(entry->value)) return 1;
                } else if (javan_registered_type_id(element) <= 0) {
                    return 1;
                }
                unsupported = "application-defined map entry queries are not supported in entry views";
            } else {
                if (javan_map_key_view_query_supported(element)) return 1;
                unsupported = (flags & JAVAN_LIST_VIEW_MAP_VALUES) != 0
                    ? "application-defined map value queries are not supported in value views"
                    : "application-defined map key queries are not supported in key views";
            }
            javan_pending_throw("java/lang/UnsupportedOperationException", javan_string_from(unsupported),
                NULL, NULL, NULL, -1, -1, NULL);
            return 0;
        }

        static int javan_map_entry_view_index(javan_object_map* map, void* element) {
            if (!javan_object_builtin_instance_of(element, JAVAN_BUILTIN_INSTANCEOF_MAP_ENTRY)) return -1;
            javan_map_entry_state* entry = (javan_map_entry_state*) element;
            int index = javan_map_find(map, entry->key);
            return index >= 0 && javan_object_equals(entry->value, javan_map_value_unchecked(map, index)) ? index : -1;
        }

        int javan_list_contains(void* value, void* element) {
            javan_object_list* list = javan_list_checked(value);
            javan_object_list* owner = javan_list_storage_owner(list);
            if ((owner->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                javan_object_map* map = (javan_object_map*) owner->backing;
                javan_runtime_lock_enter();
                int result = 0;
                if (javan_map_view_check_query(owner->view_flags, element)) {
                    if ((owner->view_flags & JAVAN_LIST_VIEW_MAP_ENTRIES) != 0) {
                        result = javan_map_entry_view_index(map, element) >= 0;
                    } else if ((owner->view_flags & JAVAN_LIST_VIEW_MAP_VALUES) != 0) {
                        result = javan_map_contains_value_java(map, element);
                    } else {
                        result = javan_map_contains_key_java(map, element);
                    }
                }
                javan_runtime_lock_leave();
                return result;
            }
            int length = javan_list_logical_length(list);
            for (int index = 0; index < length; index++) {
                if (javan_object_equals(javan_list_get_unchecked(list, index), element) != 0) {
                    return 1;
                }
            }
            return 0;
        }

        void javan_register_collection_equals_resolver(javan_collection_equals_resolver_fn resolver) {
            atomic_store_explicit(&javan_collection_equals_resolver, resolver, memory_order_release);
        }

        static int javan_list_rejects_null_search(javan_object_list* list) {
            while (list != NULL) {
                if ((list->view_flags & JAVAN_LIST_REJECT_NULL_SEARCH) != 0) {
                    return 1;
                }
                if ((list->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                    break;
                }
                list = list->backing;
            }
            return 0;
        }

        static int javan_list_custom_index_of(
            void* value, void* element, javan_collection_equals_fn equals, int reverse, int identity_first
        ) {
            void* list_root = value;
            void* element_root = element;
            void* current = NULL;
            void** roots[] = { &list_root, &element_root, &current };
            javan_root_frame_push(roots, 3);
            int index = 0;
            if (reverse != 0) {
                javan_runtime_lock_enter();
                index = javan_list_logical_length(javan_list_checked(list_root)) - 1;
                javan_runtime_lock_leave();
            }
            int result = -1;
            for (;;) {
                javan_runtime_lock_enter();
                javan_object_list* list = javan_list_checked(list_root);
                if (index < 0 || index >= javan_list_logical_length(list)) {
                    javan_runtime_lock_leave();
                    break;
                }
                int current_index = index;
                index += reverse != 0 ? -1 : 1;
                current = javan_list_get_unchecked(list, current_index);
                javan_runtime_lock_leave();
                int equal = identity_first != 0 && element_root == current ? 1 : equals(element_root, current);
                if (javan_pending_has()) break;
                if (equal != 0) { result = current_index; break; }
            }
            javan_root_frame_pop(roots);
            return result;
        }

        int javan_list_contains_java(void* value, void* element) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_object_list* owner = javan_list_storage_owner(javan_list_checked(value));
            if ((owner->view_flags & JAVAN_LIST_VIEW_MAP_KEYS) != 0 && !javan_map_key_view_query_supported(element)) {
                javan_runtime_lock_enter();
                void* map_root = owner->backing;
                void* key_root = element;
                javan_object_map* storage = (javan_object_map*) map_root;
                while (storage->backing != NULL) storage = storage->backing;
                if ((storage->view_flags & JAVAN_MAP_SORTED) != 0) {
                    javan_map_view_check_query(owner->view_flags, element);
                    javan_runtime_lock_leave();
                    return 0;
                }
                void** roots[] = { &map_root, &key_root };
                javan_root_frame_push(roots, 2);
                javan_runtime_lock_leave();
                int result = javan_map_contains_key_java(map_root, key_root);
                javan_root_frame_pop(roots);
                return result;
            }
            if ((owner->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                if ((owner->view_flags & JAVAN_LIST_VIEW_MAP_VALUES) != 0 && element != NULL) {
                    javan_collection_equals_resolver_fn resolver = atomic_load_explicit(
                        &javan_collection_equals_resolver, memory_order_acquire
                    );
                    javan_collection_equals_fn equals = resolver == NULL ? NULL : resolver(element);
                    if (equals != NULL) return javan_list_custom_index_of(value, element, equals, 0, 1) >= 0;
                }
                return javan_list_contains(value, element);
            }
            if (element == NULL) {
                javan_runtime_lock_enter();
                int reject_null = javan_list_rejects_null_search(javan_list_checked(value));
                javan_runtime_lock_leave();
                if (reject_null != 0) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    return 0;
                }
                return javan_list_contains(value, NULL);
            }
            javan_collection_equals_resolver_fn resolver = atomic_load_explicit(
                &javan_collection_equals_resolver, memory_order_acquire
            );
            javan_collection_equals_fn equals = resolver == NULL || element == NULL ? NULL : resolver(element);
            if (equals == NULL) {
                return javan_list_contains(value, element);
            }
            return javan_list_custom_index_of(value, element, equals, 0, 0) >= 0;
        }

        static int javan_list_index_of_with_equality(void* value, void* element, int reverse) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return -1;
            }
            if (element == NULL) {
                javan_runtime_lock_enter();
                int reject_null = javan_list_rejects_null_search(javan_list_checked(value));
                javan_runtime_lock_leave();
                if (reject_null != 0) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    return -1;
                }
                return reverse != 0 ? javan_list_last_index_of(value, NULL) : javan_list_index_of(value, NULL);
            }
            javan_collection_equals_resolver_fn resolver = atomic_load_explicit(
                &javan_collection_equals_resolver, memory_order_acquire
            );
            javan_collection_equals_fn equals = resolver == NULL || element == NULL ? NULL : resolver(element);
            if (equals == NULL) {
                return reverse != 0 ? javan_list_last_index_of(value, element) : javan_list_index_of(value, element);
            }
            return javan_list_custom_index_of(value, element, equals, reverse, 0);
        }

        int javan_list_index_of_java(void* value, void* element) {
            return javan_list_index_of_with_equality(value, element, 0);
        }

        int javan_list_last_index_of_java(void* value, void* element) {
            return javan_list_index_of_with_equality(value, element, 1);
        }

        int javan_list_index_of(void* value, void* element) {
            javan_object_list* list = javan_list_checked(value);
            int length = javan_list_logical_length(list);
            for (int index = 0; index < length; index++) {
                if (javan_object_equals(javan_list_get_unchecked(list, index), element) != 0) {
                    return index;
                }
            }
            return -1;
        }

        int javan_list_last_index_of(void* value, void* element) {
            javan_object_list* list = javan_list_checked(value);
            for (int index = javan_list_logical_length(list) - 1; index >= 0; index--) {
                if (javan_object_equals(javan_list_get_unchecked(list, index), element) != 0) {
                    return index;
                }
            }
            return -1;
        }

        """;

    private static final String SOURCE_COLLECTIONS_REMOVAL = """
        int javan_list_remove(void* value, void* element) {
            javan_object_list* list = javan_list_checked(value);
            javan_list_mutable_checked(list);
            int length = javan_list_logical_length(list);
            for (int index = 0; index < length; index++) {
                if (javan_object_equals(javan_list_get_unchecked(list, index), element) == 0) {
                    continue;
                }
                if (index + 1 < length) {
                    memmove(list->values + index, list->values + index + 1, (unsigned long) (length - index - 1) * sizeof(void*));
                }
                list->length--;
                list->values[list->length] = NULL;
                list->mod_count++;
                return 1;
            }
            return 0;
        }

        int javan_collection_remove_java(void* value, void* element) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_runtime_lock_enter();
            javan_object_list* list = javan_list_checked(value);
            javan_object_list* owner = javan_list_storage_owner(list);
            if ((owner->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                javan_object_map* map = (javan_object_map*) owner->backing;
                int result = 0;
                javan_collection_equals_fn custom_equals = NULL;
                if ((owner->view_flags & JAVAN_LIST_VIEW_MAP_VALUES) != 0 && element != NULL) {
                    javan_collection_equals_resolver_fn resolver = atomic_load_explicit(
                        &javan_collection_equals_resolver, memory_order_acquire
                    );
                    custom_equals = resolver == NULL ? NULL : resolver(element);
                }
                if (list->immutable != 0 || (map->view_flags & JAVAN_MAP_VIEW_UNMODIFIABLE) != 0) {
                    javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else if (element == NULL && javan_map_has_concurrent_backing(map) != 0
                    && (owner->view_flags & JAVAN_LIST_VIEW_MAP_VALUES) == 0) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else if (custom_equals != NULL) {
                    void* list_root = value;
                    void* element_root = element;
                    void* iterator_root = NULL;
                    void* current = NULL;
                    void** roots[] = { &list_root, &element_root, &iterator_root, &current };
                    javan_root_frame_push(roots, 4);
                    iterator_root = javan_list_iterator(list_root);
                    javan_runtime_lock_leave();
                    int has_next = javan_iterator_has_next(iterator_root);
                    while (has_next) {
                        javan_iterator_next_into(&current, iterator_root);
                        if (javan_pending_has()) break;
                        has_next = javan_iterator_has_next(iterator_root);
                        int equal = custom_equals(element_root, current);
                        if (javan_pending_has()) break;
                        if (equal != 0) {
                            javan_list_iterator_remove(iterator_root);
                            result = javan_pending_has() == 0;
                            break;
                        }
                    }
                    javan_root_frame_pop(roots);
                    return result;
                } else if (!javan_map_view_check_query(owner->view_flags, element)) {
                    javan_runtime_lock_leave();
                    return 0;
                } else if ((owner->view_flags & JAVAN_LIST_VIEW_MAP_ENTRIES) != 0) {
                    int index = javan_map_entry_view_index(map, element);
                    if (index >= 0) {
                        javan_map_remove_at_index(map, index);
                        result = javan_pending_has() == 0;
                    }
                } else if ((owner->view_flags & JAVAN_LIST_VIEW_MAP_VALUES) != 0) {
                    int length = javan_map_logical_length(map);
                    for (int index = 0; index < length; index++) {
                        if (javan_object_equals(javan_map_value_unchecked(map, index), element)) {
                            javan_map_remove_at_index(map, index);
                            result = javan_pending_has() == 0;
                            break;
                        }
                    }
                } else {
                    int index = javan_map_find(map, element);
                    if (index >= 0) {
                        javan_map_remove_at_index(map, index);
                        result = javan_pending_has() == 0;
                    }
                }
                javan_runtime_lock_leave();
                return result;
            }
            int singleton = (list->view_flags & JAVAN_LIST_SINGLETON_COLLECTION) != 0;
            if ((list->view_flags & JAVAN_LIST_EMPTY_COLLECTION) != 0) {
                javan_runtime_lock_leave();
                return 0;
            }
            if (list->immutable != 0 && singleton == 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return 0;
            }
            javan_collection_equals_resolver_fn resolver = atomic_load_explicit(
                &javan_collection_equals_resolver, memory_order_acquire
            );
            javan_collection_equals_fn equals = resolver == NULL || element == NULL ? NULL : resolver(element);
            if (equals == NULL) {
                int result = 0;
                if (singleton != 0) {
                    if (javan_list_contains(list, element) != 0) {
                        javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    }
                } else {
                    result = javan_list_remove(list, element);
                }
                javan_runtime_lock_leave();
                return result;
            }
            void* list_root = value;
            void* element_root = element;
            void** roots[] = { &list_root, &element_root };
            javan_root_frame_push(roots, 2);
            javan_runtime_lock_leave();
            int index = javan_list_custom_index_of(list_root, element_root, equals, 0, 0);
            javan_runtime_lock_enter();
            list = javan_list_checked(list_root);
            int result = 0;
            if (!javan_pending_has() && index >= 0) {
                if (singleton != 0) {
                    javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else if (index >= javan_list_logical_length(list)) {
                    javan_pending_throw("java/lang/ArrayIndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else {
                    javan_arraylist_remove_at(list, index);
                    result = 1;
                }
            }
            javan_runtime_lock_leave();
            javan_root_frame_pop(roots);
            return result;
        }

        static int javan_list_filter_all_checked(void* value, void* other, int retain, int java_errors) {
            javan_object_list* list = javan_list_checked(value);
            javan_object_list* probe = javan_list_checked(other);
            javan_list_mutable_checked(list);
            if (javan_list_storage_owner(list) == javan_list_storage_owner(probe)) {
                int changed = retain == 0 && javan_list_logical_length(list) != 0;
                if (changed != 0) {
                    javan_list_clear(value);
                }
                return changed;
            }
            void* element = NULL;
            void** roots[] = { (void**) &list, (void**) &probe, &element };
            javan_root_frame_push(roots, 3);
            int length = javan_list_logical_length(list);
            int expected_mod_count = javan_list_observed_mod_count(list);
            int write_index = 0;
            int changed = 0;
            int list_receiver = java_errors != 0 && javan_list_is_set(list) == 0;
            int check_null = list_receiver != 0 && javan_list_rejects_null_search(probe) != 0;
            javan_collection_equals_resolver_fn resolver = list_receiver == 0 ? NULL : atomic_load_explicit(
                &javan_collection_equals_resolver, memory_order_acquire
            );
            int uses_custom_equality = resolver != NULL && javan_list_is_set(probe) == 0;
            for (int index = 0; index < length; index++) {
                element = javan_list_get_unchecked(list, index);
                int null_failure = check_null != 0 && element == NULL;
                int contains = 0;
                if (null_failure == 0) {
                    javan_collection_equals_fn equals = uses_custom_equality != 0 && element != NULL
                        ? resolver(element) : NULL;
                    if (equals != NULL) {
                        javan_runtime_lock_leave();
                        contains = javan_list_custom_index_of(probe, element, equals, 0, 0) >= 0;
                        javan_runtime_lock_enter();
                        if (javan_list_observed_mod_count(list) != expected_mod_count) {
                            if (!javan_pending_has()) {
                                javan_pending_throw("java/util/ConcurrentModificationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                            }
                            javan_root_frame_pop(roots);
                            return 0;
                        }
                    } else {
                        contains = javan_list_contains(probe, element);
                    }
                }
                if (null_failure != 0 || (java_errors != 0 && javan_pending_has())) {
                    if (changed != 0) {
                        int remaining = length - index;
                        memmove(list->values + write_index, list->values + index,
                            (unsigned long) remaining * sizeof(void*));
                        int new_length = write_index + remaining;
                        memset(list->values + new_length, 0, (unsigned long) (length - new_length) * sizeof(void*));
                        list->length = new_length;
                        list->mod_count++;
                    }
                    if (null_failure != 0) {
                        javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    }
                    javan_root_frame_pop(roots);
                    return 0;
                }
                if ((retain != 0) != (contains != 0)) {
                    changed = 1;
                    continue;
                }
                list->values[write_index++] = element;
            }
            if (changed != 0) {
                memset(list->values + write_index, 0, (unsigned long) (length - write_index) * sizeof(void*));
                list->length = write_index;
                list->mod_count++;
            }
            javan_root_frame_pop(roots);
            return changed;
        }

        int javan_list_remove_all(void* value, void* other) {
            return javan_list_filter_all_checked(value, other, 0, 0);
        }

        int javan_list_retain_all(void* value, void* other) {
            return javan_list_filter_all_checked(value, other, 1, 0);
        }

        static int javan_collection_filter_all_java(void* value, void* other, int retain) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_runtime_lock_enter();
            javan_object_list* list = javan_list_checked(value);
            int result = 0;
            javan_object_list* owner = javan_list_storage_owner(list);
            if ((owner->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                javan_object_map* map = (javan_object_map*) owner->backing;
                if (list->immutable != 0 || (map->view_flags & JAVAN_MAP_VIEW_UNMODIFIABLE) != 0) {
                    javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else if (other == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else {
                    javan_object_list* probe = javan_list_checked(other);
                    javan_object_list* probe_owner = javan_list_storage_owner(probe);
                    javan_object_map* map_owner = map;
                    while (map_owner->backing != NULL) map_owner = map_owner->backing;
                    javan_object_map* probe_map = (probe_owner->view_flags & JAVAN_LIST_VIEW_MAP) != 0
                        ? (javan_object_map*) probe_owner->backing : NULL;
                    while (probe_map != NULL && probe_map->backing != NULL) probe_map = probe_map->backing;
                    if (probe_map == map_owner
                        && (owner->view_flags & JAVAN_LIST_VIEW_MAP) == (probe_owner->view_flags & JAVAN_LIST_VIEW_MAP)) {
                        if (retain == 0 && javan_list_logical_length(list) != 0) {
                            javan_map_clear_java(map);
                            result = javan_pending_has() == 0;
                        }
                    } else {
                        void* element = NULL;
                        void** roots[] = { (void**) &list, (void**) &probe, &element };
                        javan_root_frame_push(roots, 3);
                        int probe_length = javan_list_logical_length(probe);
                        int target_length = javan_list_logical_length(list);
                        int iterate_probe = retain == 0 && (owner->view_flags & JAVAN_LIST_VIEW_MAP_KEYS) != 0
                            && target_length > probe_length;
                        if (probe_length == 0) {
                            if (retain != 0 && target_length != 0) {
                                javan_map_clear_java(map);
                                result = javan_pending_has() == 0;
                            }
                        } else {
                            javan_object_list* checked = iterate_probe != 0 ? probe : list;
                            int checked_length = iterate_probe != 0 ? probe_length : target_length;
                            for (int index = 0; index < checked_length; index++) {
                                element = javan_list_get_unchecked(checked, index);
                                if (!javan_map_view_check_query(owner->view_flags, element)) break;
                            }
                        }
                        if (probe_length != 0 && !javan_pending_has() && iterate_probe != 0) {
                            for (int index = 0; index < probe_length; index++) {
                                element = javan_list_get_unchecked(probe, index);
                                int removed = javan_collection_remove_java(list, element);
                                if (javan_pending_has()) break;
                                if (removed != 0) result = 1;
                            }
                        } else if (probe_length != 0 && !javan_pending_has()) {
                            for (int index = 0; index < javan_list_logical_length(list);) {
                                element = javan_list_get_unchecked(list, index);
                                int contains = javan_list_contains_java(probe, element);
                                if (javan_pending_has()) break;
                                if ((retain != 0) != (contains != 0)) {
                                    int removed = javan_collection_remove_java(list, element);
                                    if (javan_pending_has()) break;
                                    if (removed == 0) {
                                        javan_pending_throw("java/util/ConcurrentModificationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                                        break;
                                    }
                                    result = 1;
                                } else {
                                    index++;
                                }
                            }
                        }
                        javan_root_frame_pop(roots);
                    }
                }
            } else if ((list->view_flags & JAVAN_LIST_EMPTY_COLLECTION) != 0) {
                if (other == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                }
            } else if ((list->view_flags & JAVAN_LIST_SINGLETON_COLLECTION) != 0) {
                if (other == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else if (retain != 0 || javan_list_logical_length(javan_list_checked(other)) != 0) {
                    javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                }
            } else if (list->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
            } else if (other == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
            } else {
                result = javan_list_filter_all_checked(value, other, retain, 1);
            }
            javan_runtime_lock_leave();
            return result;
        }

        int javan_list_remove_all_java(void* value, void* other) {
            return javan_collection_filter_all_java(value, other, 0);
        }

        int javan_list_retain_all_java(void* value, void* other) {
            return javan_collection_filter_all_java(value, other, 1);
        }

        static int javan_list_contains_all_checked(void* value, void* other, int java_errors) {
            javan_object_list* list = javan_list_checked(value);
            javan_object_list* probe = javan_list_checked(other);
            javan_object_list* snapshot = NULL;
            void* element = NULL;
            void** javan_list_contains_all_roots[] = {
                (void**) &list,
                (void**) &probe,
                (void**) &snapshot,
                &element
            };
            javan_root_frame_push(javan_list_contains_all_roots, 4);
            int probe_length = javan_list_logical_length(probe);
            if ((javan_list_storage_owner(probe)->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                snapshot = javan_list_new_with_capacity(probe_length, 0);
                for (int index = 0; index < probe_length; index++) {
                    javan_list_append_raw(snapshot, javan_list_get_unchecked(probe, index));
                }
                probe = snapshot;
            }
            javan_collection_equals_resolver_fn resolver = java_errors == 0 ? NULL : atomic_load_explicit(
                &javan_collection_equals_resolver, memory_order_acquire
            );
            int uses_custom_equality = resolver != NULL
                && (javan_list_storage_owner(list)->view_flags & JAVAN_LIST_VIEW_MAP) == 0
                && (javan_list_is_set(list) == 0
                    || (javan_list_storage_owner(list)->view_flags & JAVAN_LIST_SINGLETON_COLLECTION) != 0);
            for (int index = 0; index < probe_length; index++) {
                element = javan_list_get_unchecked(probe, index);
                if (java_errors != 0 && element == NULL && javan_list_rejects_null_search(list) != 0) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    javan_root_frame_pop(javan_list_contains_all_roots);
                    return 0;
                }
                javan_collection_equals_fn equals = uses_custom_equality != 0 && element != NULL
                    ? resolver(element) : NULL;
                int contains;
                if (equals != NULL) {
                    javan_runtime_lock_leave();
                    contains = javan_list_custom_index_of(list, element, equals, 0, 0) >= 0;
                    javan_runtime_lock_enter();
                } else {
                    contains = javan_list_contains(list, element);
                }
                if (contains == 0 || (java_errors != 0 && javan_pending_has())) {
                    javan_root_frame_pop(javan_list_contains_all_roots);
                    return 0;
                }
            }
            javan_root_frame_pop(javan_list_contains_all_roots);
            return 1;
        }

        int javan_list_contains_all(void* value, void* other) {
            javan_runtime_lock_enter();
            int result = javan_list_contains_all_checked(value, other, 0);
            javan_runtime_lock_leave();
            return result;
        }

        int javan_list_contains_all_java(void* value, void* other) {
            if (value == NULL || other == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_runtime_lock_enter();
            int result = javan_list_contains_all_checked(value, other, 1);
            javan_runtime_lock_leave();
            return result;
        }

        static void javan_list_clear_prechecked(javan_object_list* list) {
            javan_runtime_lock_enter();
            int length = javan_list_logical_length(list);
            if (length != 0) {
                memset(list->values, 0, (unsigned long) length * sizeof(void*));
                list->length = 0;
                list->mod_count++;
            }
            javan_runtime_lock_leave();
        }

        void javan_list_clear(void* value) {
            javan_object_list* list = javan_list_checked(value);
            javan_list_mutable_checked(list);
            javan_list_clear_prechecked(list);
        }

        void javan_collection_clear_java(void* value) {
            javan_object_list* list = javan_list_checked(value);
            javan_object_list* owner = javan_list_storage_owner(list);
            if ((owner->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                if (list->immutable != 0) {
                    javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else {
                    javan_map_clear_java((javan_object_map*) owner->backing);
                }
                return;
            }
            if ((list->view_flags & JAVAN_LIST_EMPTY_COLLECTION) != 0) {
                return;
            }
            if (list->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return;
            }
            javan_list_clear_prechecked(list);
        }

        void* javan_list_get(void* value, int index) {
            javan_object_list* list = javan_list_checked(value);
            javan_list_bounds_checked(list, index);
            return javan_list_get_unchecked(list, index);
        }

        void* javan_list_get_java(void* value, int index) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            javan_object_list* list = javan_list_checked(value);
            if (index < 0 || index >= javan_list_logical_length(list)) {
                javan_pending_throw("java/lang/IndexOutOfBoundsException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            return javan_list_get_unchecked(list, index);
        }

        static void* javan_list_get_endpoint(void* value, int last) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            javan_object_list* list = javan_list_checked(value);
            int length = javan_list_logical_length(list);
            if (length == 0) {
                javan_pending_throw("java/util/NoSuchElementException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            return javan_list_get_unchecked(list, last ? length - 1 : 0);
        }

        void* javan_list_get_first(void* value) {
            return javan_list_get_endpoint(value, 0);
        }

        void* javan_list_get_last(void* value) {
            return javan_list_get_endpoint(value, 1);
        }

        void javan_list_iterator_at_into(void** result, void* value, int index) {
            javan_object_list* list = javan_list_checked(value);
            int map_view = (javan_list_storage_owner(list)->view_flags & JAVAN_LIST_VIEW_MAP) != 0;
            if (map_view) javan_runtime_lock_enter();
            javan_list_iterator_index_checked(list, index);
            void** javan_list_iterator_roots[] = {
                (void**) &list
            };
            javan_root_frame_push(javan_list_iterator_roots, 1);
            javan_object_iterator* iterator = (javan_object_iterator*) javan_alloc_rooted(sizeof(javan_object_iterator), result);
            iterator->magic = JAVAN_OBJECT_ITERATOR_MAGIC;
            iterator->index = index;
            iterator->expected_mod_count = javan_list_observed_mod_count(list);
            iterator->reserved = -1;
            iterator->list = list;
            iterator->last_value = NULL;
            iterator->next_value = NULL;
            iterator->next_key = NULL;
            iterator->next_ready = 0;
            if (map_view && javan_map_has_concurrent_backing((javan_object_map*) javan_list_storage_owner(list)->backing)
                && index < javan_list_logical_length(list)) {
                iterator->next_value = javan_list_get_unchecked(list, index);
                iterator->next_key = javan_map_key_unchecked((javan_object_map*) javan_list_storage_owner(list)->backing, index);
                iterator->next_ready = 1;
            }
            javan_update_runtime_allocation_kind((void*) iterator, JAVAN_RUNTIME_KIND_OBJECT_ITERATOR);
            javan_root_frame_pop(javan_list_iterator_roots);
            if (map_view) javan_runtime_lock_leave();
        }

        void javan_list_iterator_into(void** result, void* value) {
            javan_list_iterator_at_into(result, value, 0);
        }

        void* javan_list_iterator_at(void* value, int index) {
            void* result = NULL;
            void** roots[] = { &result };
            javan_root_frame_push(roots, 1);
            javan_list_iterator_at_into(&result, value, index);
            javan_root_frame_pop(roots);
            return result;
        }

        void* javan_list_iterator(void* value) {
            return javan_list_iterator_at(value, 0);
        }

        int javan_iterator_has_next(void* value) {
            javan_service_iterator* service_iterator = javan_service_iterator_or_null(value);
            if (service_iterator != NULL) {
                javan_service_iterator* iterator = service_iterator;
                return iterator->index < iterator->loader->provider_count;
            }
            javan_object_iterator* iterator = javan_iterator_checked(value);
            javan_object_list* owner = javan_list_storage_owner(iterator->list);
            if ((owner->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                javan_runtime_lock_enter();
                javan_object_map* map = (javan_object_map*) owner->backing;
                int result = javan_map_has_concurrent_backing(map) != 0
                    ? iterator->next_ready : iterator->index < javan_list_logical_length(iterator->list);
                javan_runtime_lock_leave();
                return result;
            }
            return iterator->index < javan_list_logical_length(iterator->list);
        }

        void javan_iterator_next_into(void** result, void* value) {
            javan_service_iterator* service_iterator = javan_service_iterator_or_null(value);
            if (service_iterator != NULL) {
                javan_service_iterator* iterator = service_iterator;
                void* provider = javan_service_loader_provider(iterator->loader, iterator->index);
                if (javan_pending_has() == 0) {
                    iterator->index++;
                }
                javan_runtime_lock_enter();
                *result = provider;
                javan_runtime_lock_leave();
                return;
            }
            javan_runtime_lock_enter();
            javan_object_iterator* iterator = javan_iterator_checked(value);
            javan_object_list* owner = javan_list_storage_owner(iterator->list);
            if ((owner->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                javan_object_map* map = (javan_object_map*) owner->backing;
                if (javan_map_has_concurrent_backing(map) != 0) {
                    if (iterator->next_ready == 0) {
                        javan_pending_throw("java/util/NoSuchElementException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                        javan_runtime_lock_leave();
                        return;
                    }
                    void* item = iterator->next_value;
                    void* returned_key = iterator->next_key;
                    int found = javan_map_find_identity(map, returned_key);
                    if ((owner->view_flags & JAVAN_LIST_VIEW_MAP_VALUES) != 0 && found >= 0
                        && iterator->expected_mod_count == javan_map_observed_mod_count(map)) {
                        item = javan_map_value_unchecked(map, found);
                    }
                    int length = javan_list_logical_length(iterator->list);
                    if (found >= 0) iterator->index = found + 1;
                    if (iterator->index > length) iterator->index = length;
                    iterator->reserved = iterator->index;
                    iterator->last_value = returned_key;
                    iterator->next_ready = iterator->index < length;
                    iterator->next_value = iterator->next_ready != 0
                        ? javan_list_get_unchecked(iterator->list, iterator->index) : NULL;
                    iterator->next_key = iterator->next_ready != 0
                        ? javan_map_key_unchecked(map, iterator->index) : NULL;
                    *result = item;
                    javan_runtime_lock_leave();
                    return;
                }
                if (javan_map_has_concurrent_backing(map) == 0
                    && iterator->expected_mod_count != javan_list_observed_mod_count(iterator->list)) {
                    javan_pending_throw("java/util/ConcurrentModificationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    javan_runtime_lock_leave();
                    return;
                }
                if (iterator->index >= javan_list_logical_length(iterator->list)) {
                    javan_pending_throw("java/util/NoSuchElementException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    javan_runtime_lock_leave();
                    return;
                }
                *result = javan_list_get_unchecked(iterator->list, iterator->index);
                if ((owner->view_flags & JAVAN_LIST_VIEW_MAP_ENTRIES) != 0 && map->immutable == 0) {
                    javan_map_entry_state* entry = (javan_map_entry_state*) *result;
                    entry->backing = map;
                    entry->map_index = iterator->index;
                    entry->expected_mod_count = iterator->expected_mod_count;
                }
                iterator->reserved = iterator->index;
                iterator->last_value = javan_map_key_unchecked(map, iterator->index);
                iterator->index++;
                javan_runtime_lock_leave();
                return;
            }
            javan_list_iterator_state_checked(iterator);
            if (iterator->index >= javan_list_logical_length(iterator->list)) {
                javan_pending_throw(
                    "java/util/NoSuchElementException",
                    javan_string_from("iterator exhausted"),
                    NULL,
                    NULL,
                    NULL,
                    -1,
                    -1,
                    NULL
                );
                javan_runtime_lock_leave();
                return;
            }
            *result = javan_list_get_unchecked(iterator->list, iterator->index);
            iterator->reserved = iterator->index;
            iterator->index++;
            javan_runtime_lock_leave();
        }

        void* javan_iterator_next(void* value) {
            void* result = NULL;
            void** roots[] = { &result };
            javan_root_frame_push(roots, 1);
            javan_iterator_next_into(&result, value);
            javan_root_frame_pop(roots);
            return result;
        }

        int javan_list_iterator_has_previous(void* value) {
            javan_object_iterator* iterator = javan_iterator_checked(value);
            return iterator->index > 0;
        }

        void* javan_list_iterator_previous(void* value) {
            javan_object_iterator* iterator = javan_iterator_checked(value);
            javan_list_iterator_state_checked(iterator);
            if (iterator->index <= 0) {
                javan_panic("iterator exhausted");
            }
            iterator->index--;
            iterator->reserved = iterator->index;
            return javan_list_get_unchecked(iterator->list, iterator->index);
        }

        int javan_list_iterator_next_index(void* value) {
            javan_object_iterator* iterator = javan_iterator_checked(value);
            return iterator->index;
        }

        int javan_list_iterator_previous_index(void* value) {
            javan_object_iterator* iterator = javan_iterator_checked(value);
            return iterator->index - 1;
        }

        void javan_list_iterator_remove(void* value) {
            javan_object_iterator* iterator = javan_iterator_checked(value);
            javan_object_list* owner = javan_list_storage_owner(iterator->list);
            if ((owner->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                javan_runtime_lock_enter();
                javan_object_map* map = (javan_object_map*) owner->backing;
                if (iterator->list->immutable != 0 || (map->view_flags & JAVAN_MAP_VIEW_UNMODIFIABLE) != 0
                    || (map->immutable != 0 && (map->view_flags & JAVAN_MAP_EMPTY_COLLECTION) == 0)) {
                    javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else if (javan_map_has_concurrent_backing(map) == 0
                    && iterator->expected_mod_count != javan_list_observed_mod_count(iterator->list)) {
                    javan_pending_throw("java/util/ConcurrentModificationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else if (iterator->reserved < 0) {
                    javan_pending_throw("java/lang/IllegalStateException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else if (javan_map_has_concurrent_backing(map) != 0
                    && !javan_map_key_view_query_supported(iterator->last_value)) {
                    javan_pending_throw("java/lang/UnsupportedOperationException",
                        javan_string_from("application-defined map key queries are not supported in key views"),
                        NULL, NULL, NULL, -1, -1, NULL);
                } else {
                    int removed = javan_map_has_concurrent_backing(map) != 0
                        ? javan_map_find(map, iterator->last_value)
                        : javan_map_find_identity(map, iterator->last_value);
                    if (removed >= 0) {
                        javan_map_remove_at_index(map, removed);
                        if (javan_pending_has() == 0 && removed < iterator->index) iterator->index--;
                    }
                    if (javan_pending_has() == 0) {
                        iterator->reserved = -1;
                        iterator->last_value = NULL;
                        iterator->expected_mod_count = javan_list_observed_mod_count(iterator->list);
                    }
                }
                javan_runtime_lock_leave();
                return;
            }
            javan_list_iterator_state_checked(iterator);
            if (iterator->reserved < 0) {
                javan_panic("invalid iterator state");
            }
            int removed = iterator->reserved;
            javan_arraylist_remove_at(iterator->list, removed);
            if (removed < iterator->index) {
                iterator->index--;
            }
            iterator->reserved = -1;
            iterator->expected_mod_count = javan_list_observed_mod_count(iterator->list);
        }

        void javan_list_iterator_set(void* value, void* element) {
            javan_object_iterator* iterator = javan_iterator_checked(value);
            javan_list_iterator_state_checked(iterator);
            if (iterator->reserved < 0) {
                javan_panic("invalid iterator state");
            }
            javan_arraylist_set(iterator->list, iterator->reserved, element);
        }

        void javan_list_iterator_add(void* value, void* element) {
            javan_object_iterator* iterator = javan_iterator_checked(value);
            javan_list_iterator_state_checked(iterator);
            javan_arraylist_add_at(iterator->list, iterator->index, element);
            iterator->index++;
            iterator->reserved = -1;
            iterator->expected_mod_count = javan_list_observed_mod_count(iterator->list);
        }

        static javan_object_list* javan_set_new_with_capacity(int capacity) {
            javan_object_list* set = javan_list_new_with_capacity(capacity, 0);
            set->view_flags = JAVAN_LIST_VIEW_SET;
            return set;
        }

        void* javan_hashset_new(void) {
            return javan_set_new_with_capacity(0);
        }

        static int javan_hashset_add_all_prechecked(javan_object_list* set, javan_object_list* source, int java_errors) {
            void* element = NULL;
            void** javan_hashset_add_all_roots[] = {
                (void**) &set,
                (void**) &source,
                &element
            };
            javan_root_frame_push(javan_hashset_add_all_roots, 3);
            int length = javan_list_logical_length(source);
            int changed = 0;
            for (int index = 0; index < length; index++) {
                element = javan_list_get_unchecked(source, index);
                if (set->length == INT_MAX && javan_list_contains(set, element) == 0) {
                    if (java_errors) {
                        javan_pending_throw("java/lang/OutOfMemoryError", NULL, NULL, NULL, NULL, -1, -1, NULL);
                        break;
                    }
                    javan_panic("set capacity overflow");
                }
                if (javan_set_add(set, element) != 0) {
                    changed = 1;
                }
            }
            javan_root_frame_pop(javan_hashset_add_all_roots);
            return changed;
        }

        int javan_hashset_add_all(void* value, void* collection) {
            javan_object_list* set = javan_list_checked(value);
            javan_object_list* source = javan_list_checked(collection);
            javan_list_mutable_checked(set);
            return javan_hashset_add_all_prechecked(set, source, 0);
        }

        int javan_hashset_add_all_java(void* value, void* collection) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_runtime_lock_enter();
            javan_object_list* set = javan_list_checked(value);
            int result = 0;
            if ((set->view_flags & (JAVAN_LIST_EMPTY_COLLECTION | JAVAN_LIST_SINGLETON_COLLECTION)) != 0) {
                if (collection == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else if (javan_list_logical_length(javan_list_checked(collection)) != 0) {
                    javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                }
            } else if (set->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
            } else if (collection == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
            } else {
                result = javan_hashset_add_all_prechecked(set, javan_list_checked(collection), 1);
            }
            javan_runtime_lock_leave();
            return result;
        }

        void* javan_set_empty(void) {
            javan_object_list* set = (javan_object_list*) javan_hashset_new();
            set->immutable = 1;
            set->view_flags |= JAVAN_LIST_EMPTY_COLLECTION;
            return set;
        }

        void* javan_set_of_empty(void) {
            javan_object_list* set = (javan_object_list*) javan_set_empty();
            set->view_flags = (set->view_flags & ~JAVAN_LIST_EMPTY_COLLECTION) | JAVAN_LIST_REJECT_NULL_SEARCH;
            return set;
        }

        void* javan_set_copy_of(void* collection) {
            if (collection == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            javan_object_list* source = javan_list_checked(collection);
            int map_view = (javan_list_storage_owner(source)->view_flags & JAVAN_LIST_VIEW_MAP) != 0;
            if (map_view) javan_runtime_lock_enter();
            void* result_value = NULL;
            void* element = NULL;
            void** javan_set_copy_roots[] = {
                (void**) &source,
                &result_value,
                &element
            };
            javan_root_frame_push(javan_set_copy_roots, 3);
            int length = javan_list_logical_length(source);
            result_value = javan_hashset_new();
            for (int index = 0; index < length; index++) {
                element = javan_list_get_unchecked(source, index);
                if (element == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    javan_root_frame_pop(javan_set_copy_roots);
                    if (map_view) javan_runtime_lock_leave();
                    return NULL;
                }
                javan_set_add(result_value, element);
            }
            ((javan_object_list*) result_value)->immutable = 1;
            ((javan_object_list*) result_value)->view_flags |= JAVAN_LIST_REJECT_NULL_SEARCH;
            javan_root_frame_pop(javan_set_copy_roots);
            if (map_view) javan_runtime_lock_leave();
            return result_value;
        }

        static void* javan_set_fixed_factory(void** values, int count) {
            for (int index = 0; index < count; index++) {
                if (values[index] == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    return NULL;
                }
                for (int previous = 0; previous < index; previous++) {
                    if (javan_object_equals(values[previous], values[index]) != 0) {
                        javan_pending_throw("java/lang/IllegalArgumentException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                        return NULL;
                    }
                }
            }
            void** roots[10];
            for (int index = 0; index < count; index++) {
                roots[index] = &values[index];
            }
            javan_root_frame_push(roots, count);
            javan_object_list* set = javan_set_new_with_capacity(count);
            set->view_flags |= JAVAN_LIST_REJECT_NULL_SEARCH;
            for (int index = 0; index < count; index++) {
                set->values[index] = values[index];
            }
            set->length = count;
            set->immutable = 1;
            javan_root_frame_pop(roots);
            return set;
        }

        void* javan_set_of_singleton(void* value) {
            void* values[] = { value };
            return javan_set_fixed_factory(values, 1);
        }

        void* javan_set_of_pair(void* left, void* right) {
            void* values[] = { left, right };
            return javan_set_fixed_factory(values, 2);
        }

        void* javan_set_of_triple(void* left, void* middle, void* right) {
            void* values[] = { left, middle, right };
            return javan_set_fixed_factory(values, 3);
        }

        void* javan_set_of_quadruple(void* first, void* second, void* third, void* fourth) {
            void* values[] = { first, second, third, fourth };
            return javan_set_fixed_factory(values, 4);
        }

        void* javan_set_of_quintuple(void* first, void* second, void* third, void* fourth, void* fifth) {
            void* values[] = { first, second, third, fourth, fifth };
            return javan_set_fixed_factory(values, 5);
        }

        void* javan_set_of_sextuple(void* first, void* second, void* third, void* fourth, void* fifth, void* sixth) {
            void* values[] = { first, second, third, fourth, fifth, sixth };
            return javan_set_fixed_factory(values, 6);
        }

        void* javan_set_of_septuple(void* first, void* second, void* third, void* fourth, void* fifth, void* sixth, void* seventh) {
            void* values[] = { first, second, third, fourth, fifth, sixth, seventh };
            return javan_set_fixed_factory(values, 7);
        }

        void* javan_set_of_octuple(void* first, void* second, void* third, void* fourth, void* fifth, void* sixth, void* seventh, void* eighth) {
            void* values[] = { first, second, third, fourth, fifth, sixth, seventh, eighth };
            return javan_set_fixed_factory(values, 8);
        }

        void* javan_set_of_nonuple(void* first, void* second, void* third, void* fourth, void* fifth, void* sixth, void* seventh, void* eighth, void* ninth) {
            void* values[] = { first, second, third, fourth, fifth, sixth, seventh, eighth, ninth };
            return javan_set_fixed_factory(values, 9);
        }

        void* javan_set_of_decuple(void* first, void* second, void* third, void* fourth, void* fifth, void* sixth, void* seventh, void* eighth, void* ninth, void* tenth) {
            void* values[] = { first, second, third, fourth, fifth, sixth, seventh, eighth, ninth, tenth };
            return javan_set_fixed_factory(values, 10);
        }

        void* javan_set_of_array(void* array) {
            if (array == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            javan_array_header* header = javan_array_checked(array);
            javan_array_kind_checked(header, JAVAN_ARRAY_KIND_OBJECT);
            javan_object_array* values = (javan_object_array*) header;
            void** roots[] = { (void**) &values };
            javan_root_frame_push(roots, 1);
            for (int index = 0; index < values->length; index++) {
                if (values->values[index] == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    javan_root_frame_pop(roots);
                    return NULL;
                }
                for (int previous = 0; previous < index; previous++) {
                    if (javan_object_equals(values->values[previous], values->values[index]) != 0) {
                        javan_pending_throw("java/lang/IllegalArgumentException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                        javan_root_frame_pop(roots);
                        return NULL;
                    }
                }
            }
            javan_object_list* set = javan_set_new_with_capacity(values->length);
            set->view_flags |= JAVAN_LIST_REJECT_NULL_SEARCH;
            for (int index = 0; index < values->length; index++) {
                set->values[index] = values->values[index];
            }
            set->length = values->length;
            set->immutable = 1;
            javan_root_frame_pop(roots);
            return set;
        }

        void* javan_set_singleton(void* value) {
            void* value_root = value;
            void** javan_set_singleton_roots[] = {
                (void**) &value_root
            };
            javan_root_frame_push(javan_set_singleton_roots, 1);
            javan_object_list* set = (javan_object_list*) javan_hashset_new();
            set->immutable = 1;
            set->view_flags |= JAVAN_LIST_SINGLETON_COLLECTION;
            javan_list_ensure_capacity(set, 1);
            set->values[0] = value_root;
            set->length = 1;
            javan_root_frame_pop(javan_set_singleton_roots);
            return set;
        }

        void* javan_set_unmodifiable(void* value) {
            javan_object_list* set = javan_list_checked(value);
            if (set->immutable != 0 && set->backing != NULL && (set->view_flags & JAVAN_LIST_VIEW_UNMODIFIABLE) != 0) {
                return set;
            }
            return javan_list_new_view(set, 1, JAVAN_LIST_VIEW_UNMODIFIABLE | JAVAN_LIST_VIEW_SET);
        }

        int32_t javan_set_equals(void* receiver, void* other) {
            if (receiver == NULL || other == NULL
                || javan_list_is_direct_set_value(receiver) == 0
                || javan_list_is_direct_set_value(other) == 0) {
                return 0;
            }
            if (receiver == other) {
                return 1;
            }
            javan_object_list* receiver_set = (javan_object_list*) receiver;
            javan_object_list* other_set = (javan_object_list*) other;
            int map_view = ((javan_list_storage_owner(receiver_set)->view_flags
                | javan_list_storage_owner(other_set)->view_flags) & JAVAN_LIST_VIEW_MAP) != 0;
            if (map_view) javan_runtime_lock_enter();
            int length = javan_list_logical_length(other_set);
            int result = javan_list_logical_length(receiver_set) == length;
            javan_object_list* receiver_owner = javan_list_storage_owner(receiver_set);
            if (result && (receiver_owner->view_flags & JAVAN_LIST_VIEW_MAP) != 0) {
                for (int index = 0; index < length; index++) {
                    void* element = javan_list_get_unchecked(other_set, index);
                    if ((element == NULL && javan_map_rejects_null_query((javan_object_map*) receiver_owner->backing))
                        || !javan_list_contains(receiver_set, element)) {
                        result = 0;
                        break;
                    }
                }
            } else if (result) {
                result = javan_list_contains_all(receiver_set, other_set);
            }
            if (map_view) javan_runtime_lock_leave();
            return result;
        }

        int javan_set_add(void* value, void* element) {
            javan_object_list* list = javan_list_checked(value);
            javan_list_mutable_checked(list);
            if (javan_list_contains(value, element) != 0) {
                return 0;
            }
            javan_list_append_raw(list, element);
            list->mod_count++;
            return 1;
        }

        static int javan_map_index_capacity_for(int entry_capacity) {
            if (entry_capacity <= 0) {
                return 0;
            }
            if (entry_capacity > 536870912) {
                javan_panic("map capacity is too large");
            }
            int required = entry_capacity * 2;
            int result = 8;
            while (result < required) {
                result *= 2;
            }
            return result;
        }

        static javan_object_map* javan_map_new_with_capacity_into(int capacity, int immutable, void** result) {
            if (capacity < 0) {
                javan_panic("negative map capacity");
            }
            javan_object_map* map = (javan_object_map*) javan_alloc_rooted(sizeof(javan_object_map), result);
            map->magic = JAVAN_OBJECT_MAP_MAGIC;
            map->length = 0;
            map->capacity = capacity;
            map->initial_capacity = 0;
            map->immutable = immutable;
            map->concurrent = 0;
            map->mod_count = 0;
            map->view_flags = 0;
            map->enum_key_type_id = 0;
            map->index_capacity = 0;
            map->indexed_length = -1;
            map->backing = NULL;
            map->keys = NULL;
            map->values = NULL;
            map->key_hashes = NULL;
            map->index_buckets = NULL;
            javan_update_runtime_allocation_kind((void*) map, JAVAN_RUNTIME_KIND_OBJECT_MAP);
            if (capacity > 0) {
                void** next_keys = NULL;
                void** next_values = NULL;
                int* next_hashes = NULL;
                int* next_buckets = NULL;
                int next_index_capacity = javan_map_index_capacity_for(capacity);
                void** javan_map_owner_roots[] = {
                    (void**) &map,
                    (void**) &next_keys,
                    (void**) &next_values,
                    (void**) &next_hashes,
                    (void**) &next_buckets
                };
                javan_root_frame_push(javan_map_owner_roots, 5);
                next_keys = (void**) javan_alloc((unsigned long) capacity * sizeof(void*));
                javan_update_runtime_allocation_kind((void*) next_keys, JAVAN_RUNTIME_KIND_OWNED_BUFFER);
                next_values = (void**) javan_alloc((unsigned long) capacity * sizeof(void*));
                javan_update_runtime_allocation_kind((void*) next_values, JAVAN_RUNTIME_KIND_OWNED_BUFFER);
                next_hashes = (int*) javan_alloc((unsigned long) capacity * sizeof(int));
                javan_update_runtime_allocation_kind((void*) next_hashes, JAVAN_RUNTIME_KIND_OWNED_BUFFER);
                next_buckets = (int*) javan_alloc((unsigned long) next_index_capacity * sizeof(int));
                javan_update_runtime_allocation_kind((void*) next_buckets, JAVAN_RUNTIME_KIND_OWNED_BUFFER);
                javan_runtime_lock_enter();
                map->keys = next_keys;
                map->values = next_values;
                map->key_hashes = next_hashes;
                map->index_buckets = next_buckets;
                map->index_capacity = next_index_capacity;
                map->indexed_length = 0;
                javan_runtime_lock_leave();
                javan_root_frame_pop(javan_map_owner_roots);
            }
            return map;
        }

        static javan_object_map* javan_map_new_with_capacity(int capacity, int immutable) {
            javan_object_map* map = NULL;
            void** roots[] = {(void**) &map};
            javan_root_frame_push(roots, 1);
            javan_map_new_with_capacity_into(capacity, immutable, (void**) &map);
            javan_root_frame_pop(roots);
            return map;
        }

        static javan_object_map* javan_map_new_view(javan_object_map* backing, int immutable, int view_flags) {
            if (backing == NULL) {
                javan_panic("null map backing");
            }
            javan_object_map* map = NULL;
            void** roots[] = {
                (void**) &backing,
                (void**) &map
            };
            javan_root_frame_push(roots, 2);
            map = javan_map_new_with_capacity(0, immutable);
            map->view_flags = view_flags;
            map->enum_key_type_id = backing->enum_key_type_id;
            map->backing = backing;
            map->length = 0;
            map->capacity = 0;
            map->index_capacity = 0;
            map->indexed_length = -1;
            javan_root_frame_pop(roots);
            return map;
        }

        static javan_object_map* javan_map_checked(void* value) {
            if (value == NULL) {
                javan_panic("null map");
            }
            javan_object_map* map = (javan_object_map*) value;
            if (map->magic != JAVAN_OBJECT_MAP_MAGIC || map->enum_key_type_id < 0) {
                javan_panic("unsupported map object");
            }
            return map;
        }

        static void javan_map_mutable_checked(javan_object_map* map) {
            if (map->immutable != 0) {
                javan_panic("unsupported operation on immutable map");
            }
        }

        static int javan_map_has_concurrent_backing(javan_object_map* map) {
            while (map->backing != NULL) {
                map = map->backing;
            }
            return map->concurrent != 0;
        }

        static int javan_map_rejects_null_query(javan_object_map* map) {
            while (map != NULL) {
                if (map->concurrent != 0 || (map->view_flags & JAVAN_MAP_REJECT_NULL_QUERY) != 0) {
                    return 1;
                }
                map = map->backing;
            }
            return 0;
        }

        static int javan_map_logical_length(javan_object_map* map) {
            if (map->backing != NULL) {
                return javan_map_logical_length(map->backing);
            }
            return map->length;
        }

        static int javan_map_observed_mod_count(javan_object_map* map) {
            if (map->backing != NULL) {
                return javan_map_observed_mod_count(map->backing);
            }
            return map->mod_count;
        }

        static void* javan_map_key_unchecked(javan_object_map* map, int index) {
            if (map->backing != NULL) {
                return javan_map_key_unchecked(map->backing, index);
            }
            return map->keys[index];
        }

        static void* javan_map_value_unchecked(javan_object_map* map, int index) {
            if (map->backing != NULL) {
                return javan_map_value_unchecked(map->backing, index);
            }
            return map->values[index];
        }

        static void javan_map_rebuild_index(javan_object_map* map);

        static void javan_map_ensure_capacity(javan_object_map* map, int required) {
            if (required <= map->capacity) {
                return;
            }
            int next_capacity = map->capacity <= 0 ? 8 : map->capacity * 2;
            if (map->capacity == 0 && map->initial_capacity > 0) {
                next_capacity = map->initial_capacity;
            }
            while (next_capacity < required) {
                next_capacity *= 2;
            }
            map->indexed_length = -1;
            int created_keys = map->keys == NULL;
            int created_values = map->values == NULL;
            int created_hashes = map->key_hashes == NULL;
            int created_buckets = map->index_buckets == NULL;
            void** old_keys = map->keys;
            void** old_values = map->values;
            int* old_hashes = map->key_hashes;
            int* old_buckets = map->index_buckets;
            void** next_keys = old_keys;
            void** next_values = old_values;
            int* next_hashes = old_hashes;
            int* next_buckets = old_buckets;
            int next_index_capacity = javan_map_index_capacity_for(next_capacity);
            void** javan_map_growth_roots[] = {
                (void**) &map,
                (void**) &next_keys,
                (void**) &next_values,
                (void**) &next_hashes,
                (void**) &next_buckets
            };
            javan_root_frame_push(javan_map_growth_roots, 5);
            next_keys = (void**) javan_realloc_owned_buffer(old_keys, (unsigned long) next_capacity * sizeof(void*));
            map->keys = next_keys;
            if (created_keys != 0) {
                javan_update_runtime_allocation_kind((void*) next_keys, JAVAN_RUNTIME_KIND_OWNED_BUFFER);
            } else {
                javan_heap_maybe_validate();
            }
            next_values = (void**) javan_realloc_owned_buffer(old_values, (unsigned long) next_capacity * sizeof(void*));
            map->values = next_values;
            if (created_values != 0) {
                javan_update_runtime_allocation_kind((void*) next_values, JAVAN_RUNTIME_KIND_OWNED_BUFFER);
            } else {
                javan_heap_maybe_validate();
            }
            next_hashes = (int*) javan_realloc_owned_buffer(old_hashes, (unsigned long) next_capacity * sizeof(int));
            map->key_hashes = next_hashes;
            if (created_hashes != 0) {
                javan_update_runtime_allocation_kind((void*) next_hashes, JAVAN_RUNTIME_KIND_OWNED_BUFFER);
            } else {
                javan_heap_maybe_validate();
            }
            next_buckets = (int*) javan_realloc_owned_buffer(
                old_buckets,
                (unsigned long) next_index_capacity * sizeof(int)
            );
            map->index_buckets = next_buckets;
            map->index_capacity = next_index_capacity;
            if (created_buckets != 0) {
                javan_update_runtime_allocation_kind((void*) next_buckets, JAVAN_RUNTIME_KIND_OWNED_BUFFER);
            } else {
                javan_heap_maybe_validate();
            }
            if (next_keys == NULL || next_values == NULL || next_hashes == NULL || next_buckets == NULL) {
                javan_panic("out of memory");
            }
            if (next_capacity > map->capacity) {
                memset(next_keys + map->capacity, 0, (unsigned long) (next_capacity - map->capacity) * sizeof(void*));
                memset(next_values + map->capacity, 0, (unsigned long) (next_capacity - map->capacity) * sizeof(void*));
                memset(next_hashes + map->capacity, 0, (unsigned long) (next_capacity - map->capacity) * sizeof(int));
            }
            map->capacity = next_capacity;
            map->initial_capacity = 0;
            javan_root_frame_pop(javan_map_growth_roots);
            javan_map_rebuild_index(map);
        }

        static int javan_map_key_equals(void* left, void* right) {
            if (right != NULL) {
                javan_collection_equals_resolver_fn resolver = atomic_load_explicit(&javan_map_record_equals_resolver, memory_order_acquire);
                javan_collection_equals_fn equals = resolver == NULL ? NULL : resolver(right);
                if (equals != NULL) return equals(right, left);
            }
            return javan_object_equals(left, right);
        }

        static int javan_map_bucket_slot(javan_object_map* map, int hash, void* key) {
            if (map->index_capacity <= 0 || map->index_buckets == NULL) {
                return -1;
            }
            int slot = (int) ((uint32_t) hash & (uint32_t) (map->index_capacity - 1));
            while (map->index_buckets[slot] != 0) {
                int entry_index = map->index_buckets[slot] - 1;
                if (entry_index < 0 || entry_index >= map->length) {
                    javan_panic("corrupt runtime map index");
                }
                if (map->key_hashes[entry_index] == hash
                    && javan_map_key_equals(map->keys[entry_index], key) != 0) {
                    return slot;
                }
                slot = (slot + 1) & (map->index_capacity - 1);
            }
            return slot;
        }

        static void javan_map_index_insert(javan_object_map* map, int entry_index) {
            int slot = (int) ((uint32_t) map->key_hashes[entry_index] & (uint32_t) (map->index_capacity - 1));
            while (map->index_buckets[slot] != 0) slot = (slot + 1) & (map->index_capacity - 1);
            map->index_buckets[slot] = entry_index + 1;
        }

        static void javan_map_rebuild_index(javan_object_map* map) {
            if (map->backing != NULL) {
                map->indexed_length = -1;
                return;
            }
            if (map->length == 0) {
                if (map->index_buckets != NULL && map->index_capacity > 0) {
                    memset(map->index_buckets, 0, (unsigned long) map->index_capacity * sizeof(int));
                }
                map->indexed_length = 0;
                return;
            }
            if (map->key_hashes == NULL || map->index_buckets == NULL || map->index_capacity < (map->length * 2)) {
                javan_panic("missing runtime map index storage");
            }
            memset(map->index_buckets, 0, (unsigned long) map->index_capacity * sizeof(int));
            for (int index = 0; index < map->length; index++) {
                javan_map_index_insert(map, index);
            }
            map->indexed_length = map->length;
        }

        static void javan_map_remove_at_index(javan_object_map* map, int index) {
            while (map->backing != NULL) map = map->backing;
            if (map->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return;
            }
            if (index < 0 || index >= map->length) javan_panic("invalid map removal index");
            for (int cursor = index + 1; cursor < map->length; cursor++) {
                map->keys[cursor - 1] = map->keys[cursor];
                map->values[cursor - 1] = map->values[cursor];
                map->key_hashes[cursor - 1] = map->key_hashes[cursor];
            }
            map->length--;
            map->keys[map->length] = NULL;
            map->values[map->length] = NULL;
            map->key_hashes[map->length] = 0;
            javan_map_rebuild_index(map);
            map->mod_count++;
        }

        void javan_register_enum_ordinal_resolver(int (*resolver)(int, void*)) {
            atomic_store_explicit(&javan_enum_ordinal_resolver, resolver, memory_order_release);
        }

        static int javan_map_enum_ordinal(int enum_type_id, void* key) {
            javan_enum_ordinal_resolver_fn resolver = atomic_load_explicit(&javan_enum_ordinal_resolver, memory_order_acquire);
            if (resolver == NULL) {
                return -1;
            }
            javan_runtime_lock_enter();
            const int ordinal = resolver(enum_type_id, key);
            javan_runtime_lock_leave();
            return ordinal;
        }

        static int javan_map_find(javan_object_map* map, void* key) {
            if (map->backing != NULL) {
                return javan_map_find(map->backing, key);
            }
            if (map->enum_key_type_id > 0
                && javan_map_enum_ordinal(map->enum_key_type_id, key) < 0) {
                return -1;
            }
            if (map->indexed_length == map->length && map->index_capacity > 0) {
                int hash = javan_map_key_hash(key);
                int slot = javan_map_bucket_slot(map, hash, key);
                return slot < 0 || map->index_buckets[slot] == 0
                    ? -1
                    : map->index_buckets[slot] - 1;
            }
            for (int index = 0; index < map->length; index++) {
                if (javan_map_key_equals(map->keys[index], key) != 0) {
                    return index;
                }
            }
            return -1;
        }

        static int javan_map_insertion_index(javan_object_map* map, void* key) {
            if (map->enum_key_type_id == 0) {
                return map->length;
            }
            if (key == NULL) {
                javan_panic("null EnumMap key");
            }
            int ordinal = javan_map_enum_ordinal(map->enum_key_type_id, key);
            if (ordinal < 0) {
                javan_panic("EnumMap key type mismatch");
            }
            for (int index = 0; index < map->length; index++) {
                int existing_ordinal = javan_map_enum_ordinal(
                    map->enum_key_type_id,
                    map->keys[index]
                );
                if (existing_ordinal < 0) {
                    javan_panic("corrupt EnumMap key");
                }
                if (existing_ordinal > ordinal) {
                    return index;
                }
            }
            return map->length;
        }
        """;

    private static final String SOURCE_COLLECTIONS_TAIL = """
        void javan_hashmap_new_into(void** result) {
            (void) javan_map_new_with_capacity_into(0, 0, result);
        }

        void javan_treemap_new_into(void** result) {
            javan_object_map* map = javan_map_new_with_capacity_into(0, 0, result);
            map->view_flags |= JAVAN_MAP_SORTED;
        }

        void javan_concurrent_hashmap_new_into(void** result) {
            javan_object_map* map = javan_map_new_with_capacity_into(0, 0, result);
            map->concurrent = 1;
        }

        void* javan_hashmap_new(void) {
            return javan_map_new_with_capacity(0, 0);
        }

        void* javan_treemap_new(void) {
            javan_object_map* map = javan_map_new_with_capacity(0, 0);
            map->view_flags |= JAVAN_MAP_SORTED;
            return map;
        }

        void* javan_concurrent_hashmap_new(void) {
            javan_object_map* map = javan_map_new_with_capacity(0, 0);
            map->concurrent = 1;
            return map;
        }

        void javan_enummap_initialize(void* value, void* key_type) {
            javan_object_map* map = javan_map_checked(value);
            javan_map_mutable_checked(map);
            if (key_type == NULL) {
                javan_panic("null EnumMap key type");
            }
            javan_runtime_lock_enter();
            javan_runtime_class_state* state = javan_runtime_class_checked_unlocked(key_type);
            if (state->is_enum == 0 || state->exact_type_id <= 0) {
                javan_panic("EnumMap key type is not an enum");
            }
            if (map->length != 0 || map->backing != NULL) {
                javan_panic("EnumMap initialized from non-empty map");
            }
            map->enum_key_type_id = state->exact_type_id;
            javan_runtime_lock_leave();
        }

        static int javan_hashmap_capacity_for_expected_mappings(int num_mappings) {
            if (num_mappings < 0) {
                char buffer[64];
                snprintf(buffer, sizeof(buffer), "Negative number of mappings: %d", num_mappings);
                javan_panic(buffer);
            }
            if (num_mappings < 3) {
                return num_mappings + 1;
            }
            if (num_mappings < 1073741824) {
                return (int) (((float) num_mappings / 0.75f) + 1.0f);
            }
            return 2147483647;
        }

        void* javan_hashset_new_with_expected_elements(int num_elements) {
            if (num_elements < 0) {
                char buffer[64];
                snprintf(buffer, sizeof(buffer), "Negative number of elements: %d", num_elements);
                javan_panic(buffer);
            }
            int capacity = javan_hashmap_capacity_for_expected_mappings(num_elements);
            return javan_set_new_with_capacity(capacity);
        }

        void* javan_linkedhashset_new_with_expected_elements(int num_elements) {
            if (num_elements < 0) {
                char buffer[64];
                snprintf(buffer, sizeof(buffer), "Negative number of elements: %d", num_elements);
                javan_panic(buffer);
            }
            int capacity = javan_hashmap_capacity_for_expected_mappings(num_elements);
            return javan_set_new_with_capacity(capacity);
        }

        void javan_set_initialize_capacity(void* value, int capacity) {
            javan_object_list* list = javan_list_checked(value);
            javan_list_mutable_checked(list);
            if (capacity < 0) {
                char buffer[64];
                snprintf(buffer, sizeof(buffer), "Illegal initial capacity: %d", capacity);
                javan_panic(buffer);
            }
            if (capacity == 0) {
                return;
            }
            javan_list_ensure_capacity(list, capacity);
        }

        static void javan_panic_illegal_load_factor(float load_factor) {
            char load_factor_text[32];
            char buffer[64];
            javan_format_real(load_factor_text, sizeof(load_factor_text), load_factor, 1);
            snprintf(buffer, sizeof(buffer), "Illegal load factor: %s", load_factor_text);
            javan_panic(buffer);
        }

        void javan_set_initialize_capacity_with_load_factor(void* value, int capacity, float load_factor) {
            if (!(load_factor > 0.0f)) {
                javan_panic_illegal_load_factor(load_factor);
            }
            javan_set_initialize_capacity(value, capacity);
        }

        void javan_hashmap_new_with_expected_mappings_into(void** result, int num_mappings) {
            if (num_mappings < 0) {
                char buffer[64];
                snprintf(buffer, sizeof(buffer), "Negative number of mappings: %d", num_mappings);
                void* message = NULL;
                void** roots[] = { &message };
                javan_runtime_lock_enter();
                javan_root_frame_push(roots, 1);
                message = javan_string_from(buffer);
                javan_pending_throw("java/lang/IllegalArgumentException", message, NULL, NULL, NULL, -1, -1, NULL);
                javan_root_frame_pop(roots);
                javan_runtime_lock_leave();
                return;
            }
            int initial_capacity = javan_hashmap_capacity_for_expected_mappings(num_mappings);
            javan_object_map* map = javan_map_new_with_capacity_into(0, 0, result);
            javan_runtime_lock_enter();
            map->initial_capacity = initial_capacity;
            javan_runtime_lock_leave();
        }

        void javan_linkedhashmap_new_with_expected_mappings_into(void** result, int num_mappings) {
            javan_hashmap_new_with_expected_mappings_into(result, num_mappings);
        }

        void* javan_hashmap_new_with_expected_mappings(int num_mappings) {
            void* result = NULL;
            void** roots[] = { &result };
            javan_root_frame_push(roots, 1);
            javan_hashmap_new_with_expected_mappings_into(&result, num_mappings);
            javan_root_frame_pop(roots);
            return result;
        }

        void* javan_linkedhashmap_new_with_expected_mappings(int num_mappings) {
            return javan_hashmap_new_with_expected_mappings(num_mappings);
        }

        void javan_map_initialize_capacity(void* value, int capacity) {
            javan_runtime_lock_enter();
            javan_object_map* map = javan_map_checked(value);
            javan_map_mutable_checked(map);
            if (capacity < 0) {
                javan_panic("negative map capacity");
            }
            if (capacity == 0) {
                javan_runtime_lock_leave();
                return;
            }
            if (map->backing != NULL) {
                javan_panic("unsupported map backing for capacity initialization");
            }
            map->initial_capacity = capacity;
            javan_runtime_lock_leave();
        }

        void javan_map_initialize_capacity_java(void* value, int capacity) {
            if (capacity < 0) {
                javan_runtime_lock_enter();
                javan_object_map* map = javan_map_checked(value);
                void* message = NULL;
                void** roots[] = { &message };
                javan_root_frame_push(roots, 1);
                if (map->concurrent == 0) {
                    char buffer[64];
                    snprintf(buffer, sizeof(buffer), "Illegal initial capacity: %d", capacity);
                    message = javan_string_from(buffer);
                }
                javan_pending_throw("java/lang/IllegalArgumentException", message, NULL, NULL, NULL, -1, -1, NULL);
                javan_root_frame_pop(roots);
                javan_runtime_lock_leave();
                return;
            }
            javan_map_initialize_capacity(value, capacity);
        }

        void javan_map_initialize_capacity_with_load_factor(void* value, int capacity, float load_factor) {
            if (capacity < 0) {
                javan_map_initialize_capacity_java(value, capacity);
                return;
            }
            if (!(load_factor > 0.0f)) {
                javan_runtime_lock_enter();
                javan_object_map* map = javan_map_checked(value);
                void* message = NULL;
                void** roots[] = { &message };
                javan_root_frame_push(roots, 1);
                if (map->concurrent == 0) {
                    char load_factor_text[32];
                    char buffer[64];
                    javan_format_real(load_factor_text, sizeof(load_factor_text), load_factor, 1);
                    snprintf(buffer, sizeof(buffer), "Illegal load factor: %s", load_factor_text);
                    message = javan_string_from(buffer);
                }
                javan_pending_throw("java/lang/IllegalArgumentException", message, NULL, NULL, NULL, -1, -1, NULL);
                javan_root_frame_pop(roots);
                javan_runtime_lock_leave();
                return;
            }
            javan_map_initialize_capacity(value, capacity);
        }

        void javan_map_initialize_capacity_with_load_factor_and_concurrency(
            void* value,
            int capacity,
            float load_factor,
            int concurrency_level
        ) {
            if (capacity < 0 || !(load_factor > 0.0f) || concurrency_level <= 0) {
                javan_pending_throw("java/lang/IllegalArgumentException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return;
            }
            if (capacity < concurrency_level) {
                capacity = concurrency_level;
            }
            javan_map_initialize_capacity(value, capacity);
        }

        static void* javan_map_entry_alloc(void* key, void* value) {
            void* entry_value = javan_alloc(sizeof(javan_map_entry_state));
            javan_map_entry_state* entry = (javan_map_entry_state*) entry_value;
            entry->magic = JAVAN_MAP_ENTRY_MAGIC;
            entry->map_index = -1;
            entry->expected_mod_count = 0;
            entry->key = key;
            entry->value = value;
            entry->backing = NULL;
            javan_update_runtime_allocation_kind(entry_value, JAVAN_RUNTIME_KIND_MAP_ENTRY);
            return entry_value;
        }

        void* javan_map_entry_new(void* key, void* value) {
            if (key == NULL || value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            void* key_root = key;
            void* value_root = value;
            void* entry_value = NULL;
            void** roots[] = {
                (void**) &key_root,
                (void**) &value_root,
                (void**) &entry_value
            };
            javan_root_frame_push(roots, 3);
            entry_value = javan_map_entry_alloc(key_root, value_root);
            javan_root_frame_pop(roots);
            return entry_value;
        }

        void* javan_map_empty(void) {
            javan_object_map* map = javan_map_new_with_capacity(0, 1);
            map->view_flags |= JAVAN_MAP_EMPTY_COLLECTION;
            return map;
        }

        void* javan_map_of_empty(void) {
            javan_object_map* map = (javan_object_map*) javan_map_empty();
            map->view_flags = (map->view_flags & ~JAVAN_MAP_EMPTY_COLLECTION) | JAVAN_MAP_REJECT_NULL_QUERY;
            return map;
        }

        void* javan_map_singleton(void* key, void* value) {
            void* key_root = key;
            void* value_root = value;
            javan_object_map* map = NULL;
            void** javan_map_singleton_roots[] = {
                (void**) &key_root,
                (void**) &value_root,
                (void**) &map
            };
            javan_root_frame_push(javan_map_singleton_roots, 3);
            map = javan_map_new_with_capacity(1, 1);
            map->view_flags |= JAVAN_MAP_SINGLETON_COLLECTION;
            map->keys[0] = key_root;
            map->key_hashes[0] = javan_map_key_hash(key_root);
            map->values[0] = value_root;
            map->length = 1;
            javan_root_frame_pop(javan_map_singleton_roots);
            return map;
        }

        void* javan_map_singleton_java(void* key, void* value) {
            if (key == NULL || value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            javan_object_map* map = (javan_object_map*) javan_map_singleton(key, value);
            map->view_flags = (map->view_flags & ~JAVAN_MAP_SINGLETON_COLLECTION) | JAVAN_MAP_REJECT_NULL_QUERY;
            return map;
        }

        static void* javan_map_fixed_factory(void** entries, int count) {
            for (int index = 0; index < count; index++) {
                if (entries[index * 2] == NULL || entries[index * 2 + 1] == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    return NULL;
                }
                if (javan_map_has_custom_key(entries[index * 2])) {
                    javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    return NULL;
                }
                for (int previous = 0; previous < index; previous++) {
                    if (javan_map_key_equals(entries[previous * 2], entries[index * 2]) != 0) {
                        javan_pending_throw("java/lang/IllegalArgumentException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                        return NULL;
                    }
                }
            }
            void** roots[21];
            for (int index = 0; index < count * 2; index++) {
                roots[index] = &entries[index];
            }
            javan_object_map* map = NULL;
            roots[count * 2] = (void**) &map;
            javan_root_frame_push(roots, count * 2 + 1);
            map = javan_map_new_with_capacity(count, 1);
            map->view_flags |= JAVAN_MAP_REJECT_NULL_QUERY;
            for (int index = 0; index < count; index++) {
                map->keys[index] = entries[index * 2];
                map->key_hashes[index] = javan_map_key_hash(entries[index * 2]);
                map->values[index] = entries[index * 2 + 1];
            }
            map->length = count;
            javan_root_frame_pop(roots);
            return map;
        }

        static void javan_map_fixed_java_into(void** result, void** entries, int count) {
            void* map = NULL;
            void* previous = NULL;
            *result = NULL;
            void** roots[23];
            for (int index = 0; index < count * 2; index++) roots[index] = &entries[index];
            roots[count * 2] = &map;
            roots[count * 2 + 1] = &previous;
            roots[count * 2 + 2] = result;
            javan_root_frame_push(roots, count * 2 + 3);
            javan_runtime_lock_enter();
            int custom = 0;
            for (int index = 0; index < count; index++) custom |= javan_map_has_custom_key(entries[index * 2]);
            if (!custom) {
                *result = javan_map_fixed_factory(entries, count);
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return;
            }
            map = javan_map_new_with_capacity(count, 0);
            javan_runtime_lock_leave();
            for (int index = 0; index < count; index++) {
                if (entries[index * 2] == NULL || entries[index * 2 + 1] == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    break;
                }
                javan_map_put_java_into(&previous, map, entries[index * 2], entries[index * 2 + 1]);
                if (javan_pending_has()) break;
                if (previous != NULL) {
                    javan_pending_throw("java/lang/IllegalArgumentException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    break;
                }
            }
            if (!javan_pending_has()) {
                javan_runtime_lock_enter();
                ((javan_object_map*) map)->immutable = 1;
                ((javan_object_map*) map)->view_flags |= JAVAN_MAP_REJECT_NULL_QUERY;
                *result = map;
                javan_runtime_lock_leave();
            }
            javan_root_frame_pop(roots);
        }

        void javan_map_pair_java_into(void** result, void* first_key, void* first_value, void* second_key, void* second_value) {
            void* entries[] = { first_key, first_value, second_key, second_value };
            javan_map_fixed_java_into(result, entries, 2);
        }

        void javan_map_triple_java_into(void** result, void* first_key, void* first_value, void* second_key, void* second_value, void* third_key, void* third_value) {
            void* entries[] = { first_key, first_value, second_key, second_value, third_key, third_value };
            javan_map_fixed_java_into(result, entries, 3);
        }

        void javan_map_quadruple_java_into(void** result, void* first_key, void* first_value, void* second_key, void* second_value, void* third_key, void* third_value, void* fourth_key, void* fourth_value) {
            void* entries[] = { first_key, first_value, second_key, second_value, third_key, third_value, fourth_key, fourth_value };
            javan_map_fixed_java_into(result, entries, 4);
        }

        void javan_map_quintuple_java_into(void** result, void* first_key, void* first_value, void* second_key, void* second_value, void* third_key, void* third_value, void* fourth_key, void* fourth_value, void* fifth_key, void* fifth_value) {
            void* entries[] = { first_key, first_value, second_key, second_value, third_key, third_value, fourth_key, fourth_value, fifth_key, fifth_value };
            javan_map_fixed_java_into(result, entries, 5);
        }

        void javan_map_sextuple_java_into(void** result, void* first_key, void* first_value, void* second_key, void* second_value, void* third_key, void* third_value, void* fourth_key, void* fourth_value, void* fifth_key, void* fifth_value, void* sixth_key, void* sixth_value) {
            void* entries[] = { first_key, first_value, second_key, second_value, third_key, third_value, fourth_key, fourth_value, fifth_key, fifth_value, sixth_key, sixth_value };
            javan_map_fixed_java_into(result, entries, 6);
        }

        void javan_map_septuple_java_into(void** result, void* first_key, void* first_value, void* second_key, void* second_value, void* third_key, void* third_value, void* fourth_key, void* fourth_value, void* fifth_key, void* fifth_value, void* sixth_key, void* sixth_value, void* seventh_key, void* seventh_value) {
            void* entries[] = { first_key, first_value, second_key, second_value, third_key, third_value, fourth_key, fourth_value, fifth_key, fifth_value, sixth_key, sixth_value, seventh_key, seventh_value };
            javan_map_fixed_java_into(result, entries, 7);
        }

        void javan_map_octuple_java_into(void** result, void* first_key, void* first_value, void* second_key, void* second_value, void* third_key, void* third_value, void* fourth_key, void* fourth_value, void* fifth_key, void* fifth_value, void* sixth_key, void* sixth_value, void* seventh_key, void* seventh_value, void* eighth_key, void* eighth_value) {
            void* entries[] = { first_key, first_value, second_key, second_value, third_key, third_value, fourth_key, fourth_value, fifth_key, fifth_value, sixth_key, sixth_value, seventh_key, seventh_value, eighth_key, eighth_value };
            javan_map_fixed_java_into(result, entries, 8);
        }

        void javan_map_nonuple_java_into(void** result, void* first_key, void* first_value, void* second_key, void* second_value, void* third_key, void* third_value, void* fourth_key, void* fourth_value, void* fifth_key, void* fifth_value, void* sixth_key, void* sixth_value, void* seventh_key, void* seventh_value, void* eighth_key, void* eighth_value, void* ninth_key, void* ninth_value) {
            void* entries[] = { first_key, first_value, second_key, second_value, third_key, third_value, fourth_key, fourth_value, fifth_key, fifth_value, sixth_key, sixth_value, seventh_key, seventh_value, eighth_key, eighth_value, ninth_key, ninth_value };
            javan_map_fixed_java_into(result, entries, 9);
        }

        void javan_map_decuple_java_into(void** result, void* first_key, void* first_value, void* second_key, void* second_value, void* third_key, void* third_value, void* fourth_key, void* fourth_value, void* fifth_key, void* fifth_value, void* sixth_key, void* sixth_value, void* seventh_key, void* seventh_value, void* eighth_key, void* eighth_value, void* ninth_key, void* ninth_value, void* tenth_key, void* tenth_value) {
            void* entries[] = { first_key, first_value, second_key, second_value, third_key, third_value, fourth_key, fourth_value, fifth_key, fifth_value, sixth_key, sixth_value, seventh_key, seventh_value, eighth_key, eighth_value, ninth_key, ninth_value, tenth_key, tenth_value };
            javan_map_fixed_java_into(result, entries, 10);
        }

        static void* javan_map_of_entries_unlocked(void* value) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return NULL;
            }
            javan_array_header* header = javan_array_checked(value);
            javan_array_kind_checked(header, JAVAN_ARRAY_KIND_OBJECT);
            javan_object_array* entries = (javan_object_array*) header;
            void* result_value = NULL;
            void** javan_map_of_entries_roots[] = {
                (void**) &entries,
                (void**) &result_value
            };
            javan_root_frame_push(javan_map_of_entries_roots, 2);
            result_value = javan_map_new_with_capacity(entries->length, 1);
            javan_object_map* result = (javan_object_map*) result_value;
            result->view_flags |= JAVAN_MAP_REJECT_NULL_QUERY;
            for (int index = 0; index < entries->length; index++) {
                void* entry_value = entries->values[index];
                if (entry_value == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    javan_root_frame_pop(javan_map_of_entries_roots);
                    return NULL;
                }
                javan_map_entry_state* entry = javan_map_entry_checked(entry_value);
                if (entry->key == NULL || entry->value == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    javan_root_frame_pop(javan_map_of_entries_roots);
                    return NULL;
                }
                if (javan_map_find(result, entry->key) >= 0) {
                    javan_pending_throw("java/lang/IllegalArgumentException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    javan_root_frame_pop(javan_map_of_entries_roots);
                    return NULL;
                }
                result->keys[index] = entry->key;
                result->key_hashes[index] = javan_map_key_hash(entry->key);
                result->values[index] = entry->value;
                result->length = index + 1;
            }
            javan_map_rebuild_index(result);
            javan_root_frame_pop(javan_map_of_entries_roots);
            return result;
        }

        void javan_map_of_entries_java_into(void** result, void* value) {
            void* entries_root = value;
            void* keys = NULL;
            void* elements = NULL;
            void* map = NULL;
            void* previous = NULL;
            *result = NULL;
            void** roots[] = { &entries_root, &keys, &elements, &map, &previous, result };
            javan_root_frame_push(roots, 6);
            javan_runtime_lock_enter();
            if (entries_root == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return;
            }
            javan_array_header* header = javan_array_checked(entries_root);
            javan_array_kind_checked(header, JAVAN_ARRAY_KIND_OBJECT);
            javan_object_array* entries = (javan_object_array*) header;
            int length = entries->length;
            int custom = 0;
            for (int index = 0; index < length; index++) {
                if (entries->values[index] == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    javan_runtime_lock_leave();
                    javan_root_frame_pop(roots);
                    return;
                }
                javan_map_entry_state* entry = javan_map_entry_checked(entries->values[index]);
                if (length > 1) custom |= javan_map_has_custom_key(entry->key);
            }
            if (!custom) {
                *result = javan_map_of_entries_unlocked(entries_root);
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return;
            }
            keys = javan_object_array_new(length, "[Ljava.lang.Object;");
            elements = javan_object_array_new(length, "[Ljava.lang.Object;");
            entries = (javan_object_array*) javan_array_checked(entries_root);
            for (int index = 0; index < length; index++) {
                javan_map_entry_state* entry = javan_map_entry_checked(entries->values[index]);
                ((javan_object_array*) keys)->values[index] = entry->key;
                ((javan_object_array*) elements)->values[index] = entry->value;
            }
            map = javan_map_new_with_capacity(length, 0);
            javan_runtime_lock_leave();
            for (int index = 0; index < length; index++) {
                void* key = ((javan_object_array*) keys)->values[index];
                void* element = ((javan_object_array*) elements)->values[index];
                if (key == NULL || element == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    break;
                }
                javan_map_put_java_into(&previous, map, key, element);
                if (javan_pending_has()) break;
                if (previous != NULL) {
                    javan_pending_throw("java/lang/IllegalArgumentException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    break;
                }
            }
            if (!javan_pending_has()) {
                javan_runtime_lock_enter();
                ((javan_object_map*) map)->immutable = 1;
                ((javan_object_map*) map)->view_flags |= JAVAN_MAP_REJECT_NULL_QUERY;
                *result = map;
                javan_runtime_lock_leave();
            }
            javan_root_frame_pop(roots);
        }

        """;

    private static final String SOURCE_COLLECTIONS_TAIL_CONTINUED = """
        static void* javan_map_copy_of_unlocked(void* value) {
            javan_object_map* source = javan_map_checked(value);
            void** javan_map_copy_roots[] = {
                (void**) &source
            };
            javan_root_frame_push(javan_map_copy_roots, 1);
            int length = javan_map_logical_length(source);
            javan_object_map* result = javan_map_new_with_capacity(length, 1);
            result->view_flags |= JAVAN_MAP_REJECT_NULL_QUERY;
            for (int index = 0; index < length; index++) {
                result->keys[index] = javan_map_key_unchecked(source, index);
                javan_object_map* storage = source;
                while (storage->backing != NULL) storage = storage->backing;
                result->key_hashes[index] = storage->key_hashes[index];
                result->values[index] = javan_map_value_unchecked(source, index);
            }
            result->length = length;
            javan_map_rebuild_index(result);
            javan_root_frame_pop(javan_map_copy_roots);
            return result;
        }

        void javan_map_copy_of_java_into(void** result, void* value) {
            void* source_root = value;
            void* keys = NULL;
            void* elements = NULL;
            void* copy = NULL;
            void* previous = NULL;
            *result = NULL;
            void** roots[] = { &source_root, &keys, &elements, &copy, &previous, result };
            javan_root_frame_push(roots, 6);
            javan_runtime_lock_enter();
            if (source_root == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return;
            }
            javan_object_map* source = javan_map_checked(source_root);
            if (source->immutable != 0 && source->backing == NULL
                && (source->view_flags & JAVAN_MAP_REJECT_NULL_QUERY) != 0) {
                *result = source_root;
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return;
            }
            int length = javan_map_logical_length(source);
            int custom = 0;
            if (length > 1) {
                for (int index = 0; index < length; index++) {
                    custom |= javan_map_has_custom_key(javan_map_key_unchecked(source, index));
                }
            }
            if (!custom) {
                for (int index = 0; index < length; index++) {
                    if (javan_map_key_unchecked(source, index) == NULL || javan_map_value_unchecked(source, index) == NULL) {
                        javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                        javan_runtime_lock_leave();
                        javan_root_frame_pop(roots);
                        return;
                    }
                }
                *result = javan_map_copy_of_unlocked(source_root);
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return;
            }
            keys = javan_object_array_new(length, "[Ljava.lang.Object;");
            elements = javan_object_array_new(length, "[Ljava.lang.Object;");
            source = javan_map_checked(source_root);
            for (int index = 0; index < length; index++) {
                ((javan_object_array*) keys)->values[index] = javan_map_key_unchecked(source, index);
                ((javan_object_array*) elements)->values[index] = javan_map_value_unchecked(source, index);
            }
            copy = javan_map_new_with_capacity(length, 0);
            javan_runtime_lock_leave();
            for (int index = 0; index < length; index++) {
                void* key = ((javan_object_array*) keys)->values[index];
                void* element = ((javan_object_array*) elements)->values[index];
                if (key == NULL || element == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    break;
                }
                javan_map_put_java_into(&previous, copy, key, element);
                if (javan_pending_has()) break;
                if (previous != NULL) {
                    javan_pending_throw("java/lang/IllegalArgumentException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    break;
                }
            }
            if (!javan_pending_has()) {
                javan_runtime_lock_enter();
                ((javan_object_map*) copy)->immutable = 1;
                ((javan_object_map*) copy)->view_flags |= JAVAN_MAP_REJECT_NULL_QUERY;
                *result = copy;
                javan_runtime_lock_leave();
            }
            javan_root_frame_pop(roots);
        }

        static void javan_map_put_all_unlocked(void* value, void* source_value) {
            javan_object_map* map = javan_map_checked(value);
            javan_object_map* source = javan_map_checked(source_value);
            javan_map_mutable_checked(map);
            void** javan_map_put_all_roots[] = {
                (void**) &map,
                (void**) &source
            };
            javan_root_frame_push(javan_map_put_all_roots, 2);
            int length = javan_map_logical_length(source);
            javan_map_ensure_capacity(map, map->length + length);
            for (int index = 0; index < length; index++) {
                void* key = javan_map_key_unchecked(source, index);
                void* element = javan_map_value_unchecked(source, index);
                javan_map_put(map, key, element);
            }
            javan_root_frame_pop(javan_map_put_all_roots);
        }

        void javan_map_put_all(void* value, void* source_value) {
            javan_runtime_lock_enter();
            javan_map_put_all_unlocked(value, source_value);
            javan_runtime_lock_leave();
        }

        void javan_map_put_all_java(void* value, void* source_value) {
            javan_runtime_lock_enter();
            javan_object_map* map = javan_map_checked(value);
            if ((map->view_flags & (JAVAN_MAP_EMPTY_COLLECTION | JAVAN_MAP_SINGLETON_COLLECTION)) != 0) {
                if (source_value == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else if (javan_map_logical_length(javan_map_checked(source_value)) != 0) {
                    javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                }
                javan_runtime_lock_leave();
                return;
            }
            if (map->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            if (source_value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            javan_object_map* source = javan_map_checked(source_value);
            void* key = NULL;
            void* element = NULL;
            void* previous = NULL;
            void** roots[] = { (void**) &map, (void**) &source, &key, &element, &previous };
            javan_root_frame_push(roots, 5);
            int length = javan_map_logical_length(source);
            for (int index = 0; index < length && index < javan_map_logical_length(source); index++) {
                key = javan_map_key_unchecked(source, index);
                element = javan_map_value_unchecked(source, index);
                javan_runtime_lock_leave();
                javan_map_put_java_into(&previous, map, key, element);
                javan_runtime_lock_enter();
                if (javan_pending_has() != 0) break;
            }
            javan_root_frame_pop(roots);
            javan_runtime_lock_leave();
        }

        static void* javan_map_unmodifiable_unlocked(void* value) {
            javan_object_map* map = javan_map_checked(value);
            if (map->immutable != 0 && map->backing != NULL && (map->view_flags & JAVAN_MAP_VIEW_UNMODIFIABLE) != 0) {
                return map;
            }
            return javan_map_new_view(map, 1, JAVAN_MAP_VIEW_UNMODIFIABLE);
        }

        void* javan_map_unmodifiable(void* value) {
            javan_runtime_lock_enter();
            void* result = javan_map_unmodifiable_unlocked(value);
            javan_runtime_lock_leave();
            return result;
        }

        static void* javan_map_get_unlocked(void* value, void* key) {
            javan_object_map* map = javan_map_checked(value);
            int index = javan_map_find(map, key);
            return index < 0 ? NULL : javan_map_value_unchecked(map, index);
        }

        void* javan_map_get(void* value, void* key) {
            javan_runtime_lock_enter();
            void* result = javan_map_get_unlocked(value, key);
            javan_runtime_lock_leave();
            return result;
        }

        static int javan_map_has_custom_key(void* key) {
            if (key == NULL) return 0;
            javan_collection_equals_resolver_fn eq = atomic_load_explicit(&javan_map_custom_equals_resolver, memory_order_acquire);
            javan_map_record_hash_resolver_fn hash = atomic_load_explicit(&javan_map_custom_hash_resolver, memory_order_acquire);
            return (eq != NULL && eq(key) != NULL) || (hash != NULL && hash(key) != NULL);
        }

        static int javan_map_uses_custom_key(javan_object_map* map, void* key) {
            while (map->backing != NULL) map = map->backing;
            return map->enum_key_type_id == 0 && javan_map_has_custom_key(key);
        }

        static void javan_map_custom_operation(void** result, void* value, void* key, void* element, void* expected, int operation, int* found) {
            void* map_root = value;
            void* key_root = key;
            void* element_root = element;
            void* expected_root = expected;
            void* candidate = NULL;
            *result = NULL;
            if (found != NULL) *found = 0;
            void** roots[] = {&map_root, &key_root, &element_root, &expected_root, &candidate, result};
            javan_root_frame_push(roots, 6);
            javan_collection_equals_resolver_fn eq_resolver = atomic_load_explicit(&javan_map_custom_equals_resolver, memory_order_acquire);
            javan_map_record_hash_resolver_fn hash_resolver = atomic_load_explicit(&javan_map_custom_hash_resolver, memory_order_acquire);
            javan_collection_equals_fn equals = eq_resolver == NULL ? NULL : eq_resolver(key_root);
            javan_map_record_hash_fn hash_fn = hash_resolver == NULL ? NULL : hash_resolver(key_root);
            javan_runtime_lock_enter();
            javan_object_map* storage = javan_map_checked(map_root);
            while (storage->backing != NULL) storage = storage->backing;
            int skip_hash = storage->immutable != 0 && storage->length <= 1;
            int empty_uninitialized_lookup = (operation == 0 || operation == 5 || operation == 6)
                && storage->immutable == 0 && storage->concurrent == 0 && storage->length == 0
                && (storage->view_flags & (JAVAN_MAP_TABLE_INITIALIZED | JAVAN_MAP_SORTED)) == 0;
            if (empty_uninitialized_lookup) {
                if (operation == 5) *result = element_root;
                javan_runtime_lock_leave();
                javan_root_frame_pop(roots);
                return;
            }
            javan_runtime_lock_leave();
            int hash = skip_hash ? 0 : hash_fn == NULL ? javan_map_key_hash(key_root) : hash_fn(key_root);
            if (javan_pending_has()) { javan_root_frame_pop(roots); return; }
            javan_runtime_lock_enter();
            javan_object_map* map = javan_map_checked(map_root);
            while (map->backing != NULL) map = map->backing;
            int index = -1;
            int indexed = !skip_hash && map->indexed_length == map->length && map->index_capacity > 0;
            int cursor = indexed ? (int) ((uint32_t) hash & (uint32_t) (map->index_capacity - 1)) : 0;
            for (;;) {
                if (indexed) {
                    int entry = map->index_buckets[cursor];
                    if (entry == 0) break;
                    index = entry - 1;
                    if (index < 0 || index >= map->length) javan_panic("corrupt runtime map index");
                } else {
                    if (cursor >= map->length) break;
                    index = cursor;
                }
                if (!skip_hash && map->key_hashes[index] != hash) {
                    index = -1;
                    cursor = indexed ? (cursor + 1) & (map->index_capacity - 1) : cursor + 1;
                    continue;
                }
                candidate = map->keys[index];
                if (candidate == key_root && map->immutable == 0) break;
                int version = map->mod_count;
                javan_runtime_lock_leave();
                int equal = equals == NULL ? javan_object_equals(key_root, candidate) : equals(key_root, candidate);
                if (javan_pending_has()) { javan_root_frame_pop(roots); return; }
                javan_runtime_lock_enter();
                map = javan_map_checked(map_root);
                while (map->backing != NULL) map = map->backing;
                if (map->mod_count != version) {
                    if (map->concurrent != 0) {
                        index = -1;
                        indexed = !skip_hash && map->indexed_length == map->length && map->index_capacity > 0;
                        cursor = indexed ? (int) ((uint32_t) hash & (uint32_t) (map->index_capacity - 1)) : 0;
                        continue;
                    }
                    javan_pending_throw("java/util/ConcurrentModificationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                    javan_runtime_lock_leave();
                    javan_root_frame_pop(roots);
                    return;
                }
                if (equal != 0) break;
                index = -1;
                cursor = indexed ? (cursor + 1) & (map->index_capacity - 1) : cursor + 1;
            }
            if (index >= 0) {
                *result = map->values[index];
                int value_matches = (operation != 7 && operation != 8)
                    || javan_object_equals(*result, expected_root) != 0;
                if (found != NULL) *found = value_matches;
                if (operation == 1 || operation == 4 || (operation == 3 && *result == NULL)
                    || (operation == 7 && value_matches)) map->values[index] = element_root;
                if (operation == 2 || (operation == 8 && value_matches)) {
                    javan_map_remove_at_index(map, index);
                }
            } else if (operation == 5) {
                *result = element_root;
            } else if (operation == 1 || operation == 3) {
                javan_map_ensure_capacity(map, map->length + 1);
                int index_was_current = map->indexed_length == map->length;
                map->keys[map->length] = key_root;
                map->values[map->length] = element_root;
                map->key_hashes[map->length] = hash;
                map->length++;
                map->view_flags |= JAVAN_MAP_TABLE_INITIALIZED;
                if (index_was_current) {
                    javan_map_index_insert(map, map->length - 1);
                    map->indexed_length = map->length;
                } else {
                    javan_map_rebuild_index(map);
                }
                map->mod_count++;
            }
            javan_runtime_lock_leave();
            javan_root_frame_pop(roots);
        }

        void javan_map_get_java_into(void** result, void* value, void* key) {
            *result = NULL;
            javan_runtime_lock_enter();
            if (key == NULL && javan_map_rejects_null_query(javan_map_checked(value)) != 0) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            if ((javan_map_checked(value)->view_flags & JAVAN_MAP_EMPTY_COLLECTION) == 0
                && javan_map_uses_custom_key(javan_map_checked(value), key)) {
                javan_runtime_lock_leave();
                javan_map_custom_operation(result, value, key, NULL, NULL, 0, NULL);
                return;
            }
            *result = javan_map_get_unlocked(value, key);
            javan_runtime_lock_leave();
            return;
        }

        static void* javan_map_get_or_default_unlocked(void* value, void* key, void* fallback) {
            javan_object_map* map = javan_map_checked(value);
            int index = javan_map_find(map, key);
            return index < 0 ? fallback : javan_map_value_unchecked(map, index);
        }

        void* javan_map_get_or_default(void* value, void* key, void* fallback) {
            javan_runtime_lock_enter();
            void* result = javan_map_get_or_default_unlocked(value, key, fallback);
            javan_runtime_lock_leave();
            return result;
        }

        void javan_map_get_or_default_java_into(void** result, void* value, void* key, void* fallback) {
            *result = NULL;
            javan_runtime_lock_enter();
            if (key == NULL && javan_map_rejects_null_query(javan_map_checked(value)) != 0) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            if ((javan_map_checked(value)->view_flags & JAVAN_MAP_EMPTY_COLLECTION) == 0
                && javan_map_uses_custom_key(javan_map_checked(value), key)) {
                javan_runtime_lock_leave();
                javan_map_custom_operation(result, value, key, fallback, NULL, 5, NULL);
                return;
            }
            *result = javan_map_get_or_default_unlocked(value, key, fallback);
            javan_runtime_lock_leave();
            return;
        }

        static void* javan_map_put_unlocked(void* value, void* key, void* element) {
            javan_object_map* map = javan_map_checked(value);
            javan_map_mutable_checked(map);
            int index = javan_map_find(map, key);
            if (index >= 0) {
                void* previous = map->values[index];
                map->values[index] = element;
                return previous;
            }
            int insertion_index = javan_map_insertion_index(map, key);
            void* key_root = key;
            void* element_root = element;
            void** javan_map_put_roots[] = {
                (void**) &map,
                (void**) &key_root,
                (void**) &element_root
            };
            javan_root_frame_push(javan_map_put_roots, 3);
            javan_map_ensure_capacity(map, map->length + 1);
            int index_was_current = map->indexed_length == map->length;
            for (int cursor = map->length; cursor > insertion_index; cursor--) {
                map->keys[cursor] = map->keys[cursor - 1];
                map->values[cursor] = map->values[cursor - 1];
                map->key_hashes[cursor] = map->key_hashes[cursor - 1];
            }
            map->keys[insertion_index] = key_root;
            map->values[insertion_index] = element_root;
            map->key_hashes[insertion_index] = javan_map_key_hash(key_root);
            map->length++;
            map->view_flags |= JAVAN_MAP_TABLE_INITIALIZED;
            if (index_was_current != 0 && map->enum_key_type_id == 0 && insertion_index == map->length - 1) {
                javan_map_index_insert(map, insertion_index);
                map->indexed_length = map->length;
            } else {
                javan_map_rebuild_index(map);
            }
            javan_root_frame_pop(javan_map_put_roots);
            map->mod_count++;
            return NULL;
        }

        void* javan_map_put(void* value, void* key, void* element) {
            javan_runtime_lock_enter();
            void* result = javan_map_put_unlocked(value, key, element);
            javan_runtime_lock_leave();
            return result;
        }

        void javan_map_put_java_into(void** result, void* value, void* key, void* element) {
            *result = NULL;
            javan_runtime_lock_enter();
            javan_object_map* map = javan_map_checked(value);
            if (map->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            if ((key == NULL || element == NULL) && javan_map_has_concurrent_backing(map) != 0) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            if (javan_map_uses_custom_key(javan_map_checked(value), key)) {
                javan_runtime_lock_leave();
                javan_map_custom_operation(result, value, key, element, NULL, 1, NULL);
                return;
            }
            *result = javan_map_put_unlocked(value, key, element);
            javan_runtime_lock_leave();
            return;
        }

        static void* javan_map_put_if_absent_unlocked(void* value, void* key, void* element) {
            javan_object_map* map = javan_map_checked(value);
            javan_map_mutable_checked(map);
            int index = javan_map_find(map, key);
            if (index >= 0) {
                void* previous = map->values[index];
                if (previous == NULL) {
                    map->values[index] = element;
                }
                return previous;
            }
            int insertion_index = javan_map_insertion_index(map, key);
            void* key_root = key;
            void* element_root = element;
            void** javan_map_put_absent_roots[] = {
                (void**) &map,
                (void**) &key_root,
                (void**) &element_root
            };
            javan_root_frame_push(javan_map_put_absent_roots, 3);
            javan_map_ensure_capacity(map, map->length + 1);
            int index_was_current = map->indexed_length == map->length;
            for (int cursor = map->length; cursor > insertion_index; cursor--) {
                map->keys[cursor] = map->keys[cursor - 1];
                map->values[cursor] = map->values[cursor - 1];
                map->key_hashes[cursor] = map->key_hashes[cursor - 1];
            }
            map->keys[insertion_index] = key_root;
            map->values[insertion_index] = element_root;
            map->key_hashes[insertion_index] = javan_map_key_hash(key_root);
            map->length++;
            map->view_flags |= JAVAN_MAP_TABLE_INITIALIZED;
            if (index_was_current != 0 && map->enum_key_type_id == 0 && insertion_index == map->length - 1) {
                javan_map_index_insert(map, insertion_index);
                map->indexed_length = map->length;
            } else {
                javan_map_rebuild_index(map);
            }
            javan_root_frame_pop(javan_map_put_absent_roots);
            map->mod_count++;
            return NULL;
        }

        void* javan_map_put_if_absent(void* value, void* key, void* element) {
            javan_runtime_lock_enter();
            void* result = javan_map_put_if_absent_unlocked(value, key, element);
            javan_runtime_lock_leave();
            return result;
        }

        void javan_map_put_if_absent_java_into(void** result, void* value, void* key, void* element) {
            *result = NULL;
            javan_runtime_lock_enter();
            javan_object_map* map = javan_map_checked(value);
            if (map->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            if ((key == NULL || element == NULL) && javan_map_has_concurrent_backing(map) != 0) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            if (javan_map_uses_custom_key(javan_map_checked(value), key)) {
                javan_runtime_lock_leave();
                javan_map_custom_operation(result, value, key, element, NULL, 3, NULL);
                return;
            }
            *result = javan_map_put_if_absent_unlocked(value, key, element);
            javan_runtime_lock_leave();
            return;
        }

        static void* javan_map_replace_unlocked(void* value, void* key, void* element) {
            javan_object_map* map = javan_map_checked(value);
            javan_map_mutable_checked(map);
            int index = javan_map_find(map, key);
            if (index < 0) {
                return NULL;
            }
            void* previous = javan_map_value_unchecked(map, index);
            if (map->backing != NULL) {
                map->backing->values[index] = element;
                return previous;
            }
            map->values[index] = element;
            return previous;
        }

        void* javan_map_replace(void* value, void* key, void* element) {
            javan_runtime_lock_enter();
            void* result = javan_map_replace_unlocked(value, key, element);
            javan_runtime_lock_leave();
            return result;
        }

        void javan_map_replace_java_into(void** result, void* value, void* key, void* element) {
            *result = NULL;
            javan_runtime_lock_enter();
            javan_object_map* map = javan_map_checked(value);
            if (map->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            if ((key == NULL || element == NULL) && javan_map_has_concurrent_backing(map) != 0) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            if (javan_map_uses_custom_key(javan_map_checked(value), key)) {
                javan_runtime_lock_leave();
                javan_map_custom_operation(result, value, key, element, NULL, 4, NULL);
                return;
            }
            *result = javan_map_replace_unlocked(value, key, element);
            javan_runtime_lock_leave();
            return;
        }

        static int javan_map_replace_entry_unlocked(void* value, void* key, void* expected_value, void* new_value) {
            javan_object_map* map = javan_map_checked(value);
            javan_map_mutable_checked(map);
            int index = javan_map_find(map, key);
            if (index < 0) {
                return 0;
            }
            if (javan_object_equals(javan_map_value_unchecked(map, index), expected_value) == 0) {
                return 0;
            }
            if (map->backing != NULL) {
                map->backing->values[index] = new_value;
                return 1;
            }
            map->values[index] = new_value;
            return 1;
        }

        int javan_map_replace_entry(void* value, void* key, void* expected_value, void* new_value) {
            javan_runtime_lock_enter();
            int result = javan_map_replace_entry_unlocked(value, key, expected_value, new_value);
            javan_runtime_lock_leave();
            return result;
        }

        int javan_map_replace_entry_java(void* value, void* key, void* expected_value, void* new_value) {
            javan_runtime_lock_enter();
            javan_object_map* map = javan_map_checked(value);
            if (map->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return 0;
            }
            if ((key == NULL || expected_value == NULL || new_value == NULL)
                && javan_map_has_concurrent_backing(map) != 0) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return 0;
            }
            if (javan_map_uses_custom_key(javan_map_checked(value), key)) {
                javan_runtime_lock_leave();
                void* ignored = NULL;
                int changed = 0;
                javan_map_custom_operation(&ignored, value, key, new_value, expected_value, 7, &changed);
                return changed;
            }
            int result = javan_map_replace_entry_unlocked(value, key, expected_value, new_value);
            javan_runtime_lock_leave();
            return result;
        }

        static void javan_map_clear_prechecked(javan_object_map* map) {
            if (map->backing != NULL) {
                javan_map_clear((void*) map->backing);
                return;
            }
            if (map->length == 0) {
                return;
            }
            for (int index = 0; index < map->length; index++) {
                map->keys[index] = NULL;
                map->values[index] = NULL;
                map->key_hashes[index] = 0;
            }
            map->length = 0;
            javan_map_rebuild_index(map);
            map->mod_count++;
        }

        static void javan_map_clear_unlocked(void* value) {
            javan_object_map* map = javan_map_checked(value);
            javan_map_mutable_checked(map);
            javan_map_clear_prechecked(map);
        }

        void javan_map_clear(void* value) {
            javan_runtime_lock_enter();
            javan_map_clear_unlocked(value);
            javan_runtime_lock_leave();
        }

        static void javan_map_clear_java_unlocked(void* value) {
            javan_object_map* map = javan_map_checked(value);
            if ((map->view_flags & JAVAN_MAP_EMPTY_COLLECTION) != 0) {
                return;
            }
            if (map->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return;
            }
            javan_map_clear_prechecked(map);
        }

        void javan_map_clear_java(void* value) {
            javan_runtime_lock_enter();
            javan_map_clear_java_unlocked(value);
            javan_runtime_lock_leave();
        }

        static void* javan_map_remove_unlocked(void* value, void* key) {
            javan_object_map* map = javan_map_checked(value);
            javan_map_mutable_checked(map);
            int index = javan_map_find(map, key);
            if (index < 0) {
                return NULL;
            }
            void* previous = javan_map_value_unchecked(map, index);
            javan_map_remove_at_index(map, index);
            return previous;
        }

        void* javan_map_remove(void* value, void* key) {
            javan_runtime_lock_enter();
            void* result = javan_map_remove_unlocked(value, key);
            javan_runtime_lock_leave();
            return result;
        }

        void javan_map_remove_java_into(void** result, void* value, void* key) {
            *result = NULL;
            javan_runtime_lock_enter();
            javan_object_map* map = javan_map_checked(value);
            if ((map->view_flags & JAVAN_MAP_EMPTY_COLLECTION) != 0) {
                javan_runtime_lock_leave();
                return;
            }
            if (map->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            if (key == NULL && javan_map_has_concurrent_backing(map) != 0) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return;
            }
            if (javan_map_uses_custom_key(javan_map_checked(value), key)) {
                javan_runtime_lock_leave();
                javan_map_custom_operation(result, value, key, NULL, NULL, 2, NULL);
                return;
            }
            *result = javan_map_remove_unlocked(value, key);
            javan_runtime_lock_leave();
            return;
        }

        static int javan_map_remove_entry_unlocked(void* value, void* key, void* expected_value) {
            javan_object_map* map = javan_map_checked(value);
            javan_map_mutable_checked(map);
            int index = javan_map_find(map, key);
            if (index < 0) {
                return 0;
            }
            if (javan_object_equals(javan_map_value_unchecked(map, index), expected_value) == 0) {
                return 0;
            }
            javan_map_remove_at_index(map, index);
            return 1;
        }

        int javan_map_remove_entry(void* value, void* key, void* expected_value) {
            javan_runtime_lock_enter();
            int result = javan_map_remove_entry_unlocked(value, key, expected_value);
            javan_runtime_lock_leave();
            return result;
        }

        int javan_map_remove_entry_java(void* value, void* key, void* expected_value) {
            javan_runtime_lock_enter();
            javan_object_map* map = javan_map_checked(value);
            if (map->immutable != 0) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return 0;
            }
            if ((key == NULL || expected_value == NULL) && javan_map_has_concurrent_backing(map) != 0) {
                if (key == NULL) {
                    javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                }
                javan_runtime_lock_leave();
                return 0;
            }
            if (javan_map_uses_custom_key(javan_map_checked(value), key)) {
                javan_runtime_lock_leave();
                void* ignored = NULL;
                int changed = 0;
                javan_map_custom_operation(&ignored, value, key, NULL, expected_value, 8, &changed);
                return changed;
            }
            int result = javan_map_remove_entry_unlocked(value, key, expected_value);
            javan_runtime_lock_leave();
            return result;
        }

        static int javan_map_contains_key_unlocked(void* value, void* key) {
            return javan_map_find(javan_map_checked(value), key) >= 0;
        }

        int javan_map_contains_key(void* value, void* key) {
            javan_runtime_lock_enter();
            int result = javan_map_contains_key_unlocked(value, key);
            javan_runtime_lock_leave();
            return result;
        }

        int javan_map_contains_key_java(void* value, void* key) {
            javan_runtime_lock_enter();
            if (key == NULL && javan_map_rejects_null_query(javan_map_checked(value)) != 0) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return 0;
            }
            if ((javan_map_checked(value)->view_flags & JAVAN_MAP_EMPTY_COLLECTION) == 0
                && javan_map_uses_custom_key(javan_map_checked(value), key)) {
                javan_runtime_lock_leave();
                void* ignored = NULL;
                int found = 0;
                javan_map_custom_operation(&ignored, value, key, NULL, NULL, 6, &found);
                return found;
            }
            int result = javan_map_contains_key_unlocked(value, key);
            javan_runtime_lock_leave();
            return result;
        }

        static int javan_map_contains_value_unlocked(void* value, void* expected_value) {
            javan_object_map* map = javan_map_checked(value);
            int length = javan_map_logical_length(map);
            for (int index = 0; index < length; index++) {
                if (javan_object_equals(javan_map_value_unchecked(map, index), expected_value) != 0) {
                    return 1;
                }
            }
            return 0;
        }

        int javan_map_contains_value(void* value, void* expected_value) {
            javan_runtime_lock_enter();
            int result = javan_map_contains_value_unlocked(value, expected_value);
            javan_runtime_lock_leave();
            return result;
        }

        int javan_map_contains_value_java(void* value, void* expected_value) {
            javan_runtime_lock_enter();
            if (expected_value == NULL && javan_map_rejects_null_query(javan_map_checked(value)) != 0) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                javan_runtime_lock_leave();
                return 0;
            }
            int result = javan_map_contains_value_unlocked(value, expected_value);
            javan_runtime_lock_leave();
            return result;
        }

        static int javan_map_size_unlocked(void* value) {
            return javan_map_logical_length(javan_map_checked(value));
        }

        int javan_map_size(void* value) {
            javan_runtime_lock_enter();
            int result = javan_map_size_unlocked(value);
            javan_runtime_lock_leave();
            return result;
        }

        static int javan_map_is_empty_unlocked(void* value) {
            return javan_map_logical_length(javan_map_checked(value)) == 0;
        }

        int javan_map_is_empty(void* value) {
            javan_runtime_lock_enter();
            int result = javan_map_is_empty_unlocked(value);
            javan_runtime_lock_leave();
            return result;
        }

        static void* javan_map_view_unlocked(void* value, int flags) {
            javan_object_map* map = javan_map_checked(value);
            void** javan_map_view_roots[] = { (void**) &map };
            javan_root_frame_push(javan_map_view_roots, 1);
            javan_object_list* view = javan_list_new_with_capacity(0, 0);
            view->view_flags = flags;
            if ((flags & JAVAN_LIST_VIEW_MAP_ENTRIES) == 0 && javan_map_rejects_null_query(map) != 0) {
                view->view_flags |= JAVAN_LIST_REJECT_NULL_SEARCH;
            }
            view->backing = (javan_object_list*) map;
            javan_root_frame_pop(javan_map_view_roots);
            return view;
        }

        void javan_map_key_set_into(void** result, void* value) {
            javan_runtime_lock_enter();
            *result = javan_map_view_unlocked(value, JAVAN_LIST_VIEW_SET | JAVAN_LIST_VIEW_MAP_KEYS);
            javan_runtime_lock_leave();
        }

        void* javan_map_key_set(void* value) {
            javan_runtime_lock_enter();
            void* result = javan_map_view_unlocked(value, JAVAN_LIST_VIEW_SET | JAVAN_LIST_VIEW_MAP_KEYS);
            javan_runtime_lock_leave();
            return result;
        }

        static void* javan_map_entry_set_unlocked(void* value) {
            javan_object_map* map = javan_map_checked(value);
            javan_object_map* owner = map;
            while (owner->backing != NULL) owner = owner->backing;
            if (owner->immutable == 0 && owner->concurrent == 0 && owner->enum_key_type_id == 0) {
                return javan_map_view_unlocked(map, JAVAN_LIST_VIEW_SET | JAVAN_LIST_VIEW_MAP_ENTRIES);
            }
            void* map_root = map;
            void* list_value = NULL;
            void* entry_value = NULL;
            void** roots[] = {
                (void**) &map_root,
                (void**) &list_value,
                (void**) &entry_value
            };
            javan_root_frame_push(roots, 3);
            int length = javan_map_logical_length(map);
            list_value = javan_list_new_with_capacity(length, 1);
            for (int index = 0; index < length; index++) {
                entry_value = javan_map_entry_alloc(javan_map_key_unchecked(map, index), javan_map_value_unchecked(map, index));
                javan_list_append_raw((javan_object_list*) list_value, entry_value);
                entry_value = NULL;
            }
            javan_root_frame_pop(roots);
            return list_value;
        }

        void javan_map_entry_set_into(void** result, void* value) {
            javan_runtime_lock_enter();
            *result = javan_map_entry_set_unlocked(value);
            javan_runtime_lock_leave();
        }

        void* javan_map_entry_set(void* value) {
            javan_runtime_lock_enter();
            void* result = javan_map_entry_set_unlocked(value);
            javan_runtime_lock_leave();
            return result;
        }

        void* javan_map_entry_get_key(void* value) {
            return javan_map_entry_checked(value)->key;
        }

        void* javan_map_entry_get_value(void* value) {
            return javan_map_entry_checked(value)->value;
        }

        void javan_map_entry_set_value_into(void** result, void* value, void* replacement) {
            javan_runtime_lock_enter();
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
            } else if (!javan_object_builtin_instance_of(value, JAVAN_BUILTIN_INSTANCEOF_MAP_ENTRY)) {
                javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
            } else {
                javan_map_entry_state* entry = javan_map_entry_checked(value);
                javan_object_map* map = entry->backing;
                if (map == NULL) {
                    javan_pending_throw("java/lang/UnsupportedOperationException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else if (entry->expected_mod_count != map->mod_count) {
                    javan_pending_throw("java/lang/IllegalStateException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                } else {
                    *result = map->values[entry->map_index];
                    map->values[entry->map_index] = replacement;
                    entry->value = replacement;
                }
            }
            javan_runtime_lock_leave();
        }

        void javan_map_values_into(void** result, void* value) {
            javan_runtime_lock_enter();
            *result = javan_map_view_unlocked(value, JAVAN_LIST_VIEW_MAP_VALUES);
            javan_runtime_lock_leave();
        }

        void* javan_map_values(void* value) {
            javan_runtime_lock_enter();
            void* result = javan_map_view_unlocked(value, JAVAN_LIST_VIEW_MAP_VALUES);
            javan_runtime_lock_leave();
            return result;
        }

        void* javan_materialized_lambda_new(int target_id) {
            if (target_id <= 0) {
                javan_panic("invalid materialized lambda target");
            }
            void* object_value = NULL;
            void* state_value = NULL;
            void** roots[] = {
                (void**) &object_value,
                (void**) &state_value
            };
            javan_root_frame_push(roots, 2);
            object_value = javan_alloc(sizeof(struct javan_object_header));
            struct javan_object_header* header = (struct javan_object_header*) object_value;
            header->_javan_type_id = 0;
            header->_javan_runtime_state = NULL;
            header->_javan_runtime_kind = JAVAN_RUNTIME_KIND_NONE;
            header->_javan_runtime_reserved = 0;
            state_value = javan_alloc(sizeof(javan_materialized_lambda_state));
            javan_materialized_lambda_state* state = (javan_materialized_lambda_state*) state_value;
            state->magic = JAVAN_MATERIALIZED_LAMBDA_MAGIC;
            state->target_id = target_id;
            state->capture_count = 0;
            state->captures = NULL;
            javan_update_runtime_allocation_kind(state_value, JAVAN_RUNTIME_KIND_MATERIALIZED_LAMBDA);
            header->_javan_runtime_state = state_value;
            header->_javan_runtime_kind = JAVAN_RUNTIME_KIND_MATERIALIZED_LAMBDA;
            header->_javan_runtime_reserved = 0;
            javan_update_runtime_allocation_kind(object_value, JAVAN_RUNTIME_KIND_MATERIALIZED_LAMBDA);
            javan_root_frame_pop(roots);
            return object_value;
        }

        static int javan_materialized_lambda_capture_allocation_size(
            int capture_count,
            unsigned long* size
        ) {
            if (size == NULL
                || capture_count < 0
                || capture_count > JAVAN_MATERIALIZED_LAMBDA_MAX_CAPTURES) {
                return 0;
            }
            unsigned long count = (unsigned long) capture_count;
            if (count > ULONG_MAX / sizeof(void*)) {
                return 0;
            }
            *size = count * sizeof(void*);
            return 1;
        }

        void* javan_materialized_lambda_new_with_captures(int target_id, int capture_count, ...) {
            unsigned long captures_size = 0;
            if (javan_materialized_lambda_capture_allocation_size(capture_count, &captures_size) == 0) {
                javan_panic("invalid materialized lambda capture count");
            }
            javan_check_allocation_size(captures_size);
            void* capture_values[capture_count > 0 ? capture_count : 1];
            void** capture_roots[capture_count > 0 ? capture_count : 1];
            va_list args;
            va_start(args, capture_count);
            for (int index = 0; index < capture_count; index++) {
                capture_values[index] = va_arg(args, void*);
                capture_roots[index] = &capture_values[index];
            }
            va_end(args);
            if (capture_count > 0) {
                javan_root_frame_push(capture_roots, capture_count);
            }
            void* object_value = NULL;
            void* state_value = NULL;
            void* captures_value = NULL;
            void** roots[] = {
                (void**) &object_value,
                (void**) &state_value,
                (void**) &captures_value
            };
            javan_root_frame_push(roots, 3);
            object_value = javan_materialized_lambda_new(target_id);
            struct javan_object_header* header = (struct javan_object_header*) object_value;
            state_value = header->_javan_runtime_state;
            javan_materialized_lambda_state* state = (javan_materialized_lambda_state*) state_value;
            if (capture_count > 0) {
                captures_value = javan_alloc(captures_size);
                javan_update_runtime_allocation_kind(captures_value, JAVAN_RUNTIME_KIND_OWNED_BUFFER);
                state->captures = (void**) captures_value;
                for (int index = 0; index < capture_count; index++) {
                    state->captures[index] = capture_values[index];
                }
            }
            state->capture_count = capture_count;
            javan_root_frame_pop(roots);
            if (capture_count > 0) {
                javan_root_frame_pop(capture_roots);
            }
            return object_value;
        }

        static javan_materialized_lambda_state* javan_materialized_lambda_state_node_unlocked(void* value) {
            javan_allocation_node* state_node = javan_find_allocation_locked(value, NULL);
            if (state_node == NULL
                || state_node->kind != JAVAN_HEAP_KIND_RUNTIME
                || state_node->runtime_kind != JAVAN_RUNTIME_KIND_MATERIALIZED_LAMBDA
                || state_node->size < sizeof(javan_materialized_lambda_state)) {
                return NULL;
            }
            javan_materialized_lambda_state* state = (javan_materialized_lambda_state*) value;
            unsigned long captures_size = 0;
            if (state->magic != JAVAN_MATERIALIZED_LAMBDA_MAGIC
                || state->target_id <= 0
                || javan_materialized_lambda_capture_allocation_size(
                    state->capture_count,
                    &captures_size
                ) == 0
                || (state->capture_count == 0 && state->captures != NULL)
                || (state->capture_count > 0 && state->captures == NULL)) {
                return NULL;
            }
            if (state->capture_count > 0) {
                javan_allocation_node* captures_node = javan_find_allocation_locked((void*) state->captures, NULL);
                if (captures_node == NULL
                    || captures_node->kind != JAVAN_HEAP_KIND_RUNTIME
                    || captures_node->runtime_kind != JAVAN_RUNTIME_KIND_OWNED_BUFFER
                    || captures_node->size < captures_size) {
                    return NULL;
                }
            }
            return state;
        }

        static javan_materialized_lambda_state* javan_materialized_lambda_wrapper_state_unlocked(void* value) {
            javan_allocation_node* object_node = javan_find_allocation_locked(value, NULL);
            if (object_node == NULL
                || object_node->kind != JAVAN_HEAP_KIND_RUNTIME
                || object_node->runtime_kind != JAVAN_RUNTIME_KIND_MATERIALIZED_LAMBDA
                || object_node->size < sizeof(struct javan_object_header)) {
                return NULL;
            }
            struct javan_object_header* header = (struct javan_object_header*) value;
            if (header->_javan_type_id != 0
                || header->_javan_runtime_kind != JAVAN_RUNTIME_KIND_MATERIALIZED_LAMBDA
                || header->_javan_runtime_state == NULL) {
                return NULL;
            }
            return javan_materialized_lambda_state_node_unlocked(header->_javan_runtime_state);
        }

        static int javan_materialized_lambda_is_instance_unlocked(void* value) {
            return javan_materialized_lambda_wrapper_state_unlocked(value) != NULL;
        }

        int javan_materialized_lambda_is_instance(void* value) {
            javan_runtime_lock_enter();
            int result = javan_materialized_lambda_is_instance_unlocked(value);
            javan_runtime_lock_leave();
            return result;
        }

        int javan_materialized_lambda_target_id(void* value) {
            javan_runtime_lock_enter();
            javan_materialized_lambda_state* state =
                javan_materialized_lambda_wrapper_state_unlocked(value);
            if (state == NULL) {
                javan_runtime_lock_leave();
                javan_panic("invalid materialized lambda target");
            }
            int target_id = state->target_id;
            javan_runtime_lock_leave();
            return target_id;
        }

        void* javan_materialized_lambda_capture(void* value, int capture_index) {
            javan_runtime_lock_enter();
            javan_materialized_lambda_state* state =
                javan_materialized_lambda_wrapper_state_unlocked(value);
            if (state == NULL
                || capture_index < 0
                || capture_index >= state->capture_count) {
                javan_runtime_lock_leave();
                javan_panic("invalid materialized lambda capture");
            }
            void* capture = state->captures[capture_index];
            javan_runtime_lock_leave();
            return capture;
        }

        static void* javan_string_copy(const char* value) {
            const char* source = value == NULL ? "null" : value;
            unsigned long length = strlen(source);
            void* source_root = (void*) source;
            void* result_root = NULL;
            void** javan_string_copy_roots[] = {
                (void**) &source_root,
                &result_root
            };
            javan_root_frame_push(javan_string_copy_roots, 2);
            (void) javan_alloc_runtime_rooted(
                length + 1,
                &result_root,
                JAVAN_RUNTIME_KIND_STRING
            );
            memcpy((char*) result_root, (const char*) source_root, length + 1);
            javan_root_frame_pop(javan_string_copy_roots);
            return result_root;
        }

        static void javan_string_validate_strict_utf8(const char* value) {
            const unsigned char* current = (const unsigned char*) value;
            while (*current != 0U) {
                (void) javan_utf8_next_code_point(&current, 0);
            }
        }

        void* javan_string_from(const char* value) {
            if (value == NULL) {
                return NULL;
            }
            javan_string_validate_strict_utf8(value);
            return javan_string_copy(value);
        }

        static char* javan_file_to_string(FILE* file) {
            if (file == NULL) {
                return (char*) javan_string_copy("");
            }
            fflush(file);
            if (fseek(file, 0, SEEK_END) != 0) {
                javan_panic("process output seek failed");
            }
            long length = ftell(file);
            if (length < 0) {
                javan_panic("process output length failed");
            }
            if (fseek(file, 0, SEEK_SET) != 0) {
                javan_panic("process output rewind failed");
            }
            if (length > INT_MAX) {
                javan_panic("process output is too large");
            }
            char* bytes = (char*) javan_alloc((unsigned long) (length == 0 ? 1 : length));
            unsigned long read = fread(bytes, 1, (unsigned long) length, file);
            void* bytes_root = bytes;
            void** roots[] = {
                (void**) &bytes_root
            };
            javan_root_frame_push(roots, 1);
            char* result = (char*) javan_string_from_utf8_bytes((const char*) bytes_root, (int) read);
            javan_root_frame_pop(roots);
            javan_free(bytes);
            return result;
        }

        static javan_process_result* javan_process_result_new(int exit_code, const char* stdout_value, const char* stderr_value) {
            void* stdout_root = (void*) stdout_value;
            void* stderr_root = (void*) stderr_value;
            void* result_root = NULL;
            void** javan_process_result_roots[] = {
                (void**) &stdout_root,
                (void**) &stderr_root,
                (void**) &result_root
            };
            javan_root_frame_push(javan_process_result_roots, 3);
            javan_process_result* result = (javan_process_result*) javan_alloc(sizeof(javan_process_result));
            result_root = (void*) result;
            javan_update_runtime_allocation_kind((void*) result, JAVAN_RUNTIME_KIND_PROCESS_RESULT);
            result->exit_code = exit_code;
            result->stdout_value = (char*) javan_string_copy((const char*) stdout_root);
            result->stderr_value = (char*) javan_string_copy((const char*) stderr_root);
            javan_root_frame_pop(javan_process_result_roots);
            return result;
        }
        """;

    private static final String SOURCE_COLLECTIONS_PROCESS = """

        #if defined(_WIN32)
        static int javan_windows_command_line_requires_quotes(const char* value) {
            if (value[0] == '\\0') {
                return 1;
            }
            for (unsigned long index = 0; value[index] != '\\0'; index++) {
                if (value[index] == ' ' || value[index] == '\\t' || value[index] == '"') {
                    return 1;
                }
            }
            return 0;
        }

        static char* javan_windows_command_line(javan_object_list* command, void** root_slot) {
            unsigned long capacity = 2;
            for (int index = 0; index < command->length; index++) {
                const char* value = command->values[index] == NULL ? "" : (const char*) command->values[index];
                unsigned long length = strlen(value);
                if (length > (ULONG_MAX - capacity - 3) / 2) {
                    return NULL;
                }
                capacity += length * 2 + 3;
            }
            char* result = (char*) javan_alloc_rooted(capacity, root_slot);
            char* write = result;
            for (int index = 0; index < command->length; index++) {
                const char* value = command->values[index] == NULL ? "" : (const char*) command->values[index];
                if (index > 0) {
                    *write++ = ' ';
                }
                const int quoted = javan_windows_command_line_requires_quotes(value);
                if (quoted != 0) {
                    *write++ = '"';
                }
                unsigned long slashes = 0;
                for (unsigned long position = 0; value[position] != '\\0'; position++) {
                    char character = value[position];
                    if (character == '\\\\') {
                        slashes++;
                        continue;
                    }
                    if (character == '"') {
                        for (unsigned long escaped = 0; escaped < slashes * 2 + 1; escaped++) {
                            *write++ = '\\\\';
                        }
                        *write++ = '"';
                        slashes = 0;
                        continue;
                    }
                    for (unsigned long plain = 0; plain < slashes; plain++) {
                        *write++ = '\\\\';
                    }
                    slashes = 0;
                    *write++ = character;
                }
                for (unsigned long trailing = 0; trailing < slashes * (quoted != 0 ? 2UL : 1UL); trailing++) {
                    *write++ = '\\\\';
                }
                if (quoted != 0) {
                    *write++ = '"';
                }
            }
            *write = '\\0';
            return result;
        }

        static wchar_t* javan_windows_utf8_to_wide(const char* value, void** root_slot) {
            if (value == NULL || root_slot == NULL) {
                return NULL;
            }
            int length = MultiByteToWideChar(CP_UTF8, MB_ERR_INVALID_CHARS, value, -1, NULL, 0);
            if (length <= 0 || (unsigned long) length > ULONG_MAX / sizeof(wchar_t)) {
                return NULL;
            }
            wchar_t* result = (wchar_t*) javan_alloc_rooted((unsigned long) length * sizeof(wchar_t), root_slot);
            if (MultiByteToWideChar(CP_UTF8, MB_ERR_INVALID_CHARS, value, -1, result, length) == 0) {
                javan_free(result);
                *root_slot = NULL;
                return NULL;
            }
            return result;
        }

        static char* javan_windows_process_file_text(const wchar_t* path) {
            FILE* file = _wfopen(path, L"rb");
            if (file == NULL) {
                return (char*) javan_string_copy("");
            }
            char* result = javan_file_to_string(file);
            fclose(file);
            return result;
        }

        static javan_process_result* javan_windows_process_run(void* cwd, void* command_value, long long timeout_millis) {
            javan_object_list* command = javan_list_checked(command_value);
            if (command->length <= 0) {
                return javan_process_result_new(127, "", "empty command");
            }
            void* cwd_root = cwd;
            void* command_root = command_value;
            void* command_line_root = NULL;
            void* command_line_wide_root = NULL;
            void* cwd_wide_root = NULL;
            void** roots[] = {
                (void**) &cwd_root,
                (void**) &command_root,
                &command_line_root,
                &command_line_wide_root,
                &cwd_wide_root
            };
            javan_root_frame_push(roots, 5);
            char* command_line = javan_windows_command_line(command, &command_line_root);
            if (command_line == NULL) {
                javan_root_frame_pop(roots);
                return javan_process_result_new(127, "", "process command is too large");
            }
            wchar_t* command_line_wide = javan_windows_utf8_to_wide(command_line, &command_line_wide_root);
            wchar_t* cwd_wide = cwd_root == NULL
                ? NULL
                : javan_windows_utf8_to_wide((const char*) cwd_root, &cwd_wide_root);
            if (command_line_wide == NULL || (cwd_root != NULL && cwd_wide == NULL)) {
                javan_free(command_line_root);
                command_line_root = NULL;
                if (command_line_wide_root != NULL) {
                    javan_free(command_line_wide_root);
                    command_line_wide_root = NULL;
                }
                if (cwd_wide_root != NULL) {
                    javan_free(cwd_wide_root);
                    cwd_wide_root = NULL;
                }
                javan_root_frame_pop(roots);
                return javan_process_result_new(127, "", "process path is not valid UTF-8");
            }

            wchar_t temporary_directory[MAX_PATH + 1];
            wchar_t stdout_path[MAX_PATH + 1] = {0};
            wchar_t stderr_path[MAX_PATH + 1] = {0};
            DWORD temporary_length = GetTempPathW(MAX_PATH, temporary_directory);
            if (temporary_length == 0 || temporary_length >= MAX_PATH
                || GetTempFileNameW(temporary_directory, L"jvo", 0, stdout_path) == 0
                || GetTempFileNameW(temporary_directory, L"jve", 0, stderr_path) == 0) {
                javan_free(command_line_root);
                command_line_root = NULL;
                javan_free(command_line_wide_root);
                command_line_wide_root = NULL;
                if (cwd_wide_root != NULL) {
                    javan_free(cwd_wide_root);
                    cwd_wide_root = NULL;
                }
                javan_root_frame_pop(roots);
                return javan_process_result_new(127, "", "process output capture failed");
            }
            SECURITY_ATTRIBUTES attributes;
            attributes.nLength = sizeof(attributes);
            attributes.lpSecurityDescriptor = NULL;
            attributes.bInheritHandle = TRUE;
            HANDLE stdout_handle = CreateFileW(
                stdout_path,
                GENERIC_WRITE,
                FILE_SHARE_READ | FILE_SHARE_WRITE,
                &attributes,
                CREATE_ALWAYS,
                FILE_ATTRIBUTE_TEMPORARY,
                NULL
            );
            HANDLE stderr_handle = CreateFileW(
                stderr_path,
                GENERIC_WRITE,
                FILE_SHARE_READ | FILE_SHARE_WRITE,
                &attributes,
                CREATE_ALWAYS,
                FILE_ATTRIBUTE_TEMPORARY,
                NULL
            );
            if (stdout_handle == INVALID_HANDLE_VALUE || stderr_handle == INVALID_HANDLE_VALUE) {
                if (stdout_handle != INVALID_HANDLE_VALUE) {
                    CloseHandle(stdout_handle);
                }
                if (stderr_handle != INVALID_HANDLE_VALUE) {
                    CloseHandle(stderr_handle);
                }
                if (stdout_path[0] != L'\\0') {
                    DeleteFileW(stdout_path);
                }
                if (stderr_path[0] != L'\\0') {
                    DeleteFileW(stderr_path);
                }
                javan_free(command_line_root);
                command_line_root = NULL;
                javan_free(command_line_wide_root);
                command_line_wide_root = NULL;
                if (cwd_wide_root != NULL) {
                    javan_free(cwd_wide_root);
                    cwd_wide_root = NULL;
                }
                javan_root_frame_pop(roots);
                return javan_process_result_new(127, "", "process output capture failed");
            }
            HANDLE job = CreateJobObjectW(NULL, NULL);
            JOBOBJECT_EXTENDED_LIMIT_INFORMATION limits;
            memset(&limits, 0, sizeof(limits));
            limits.BasicLimitInformation.LimitFlags = JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE;
            if (job == NULL || SetInformationJobObject(
                job, JobObjectExtendedLimitInformation, &limits, sizeof(limits)
            ) == 0) {
                if (job != NULL) {
                    CloseHandle(job);
                }
                CloseHandle(stdout_handle);
                CloseHandle(stderr_handle);
                DeleteFileW(stdout_path);
                DeleteFileW(stderr_path);
                javan_free(command_line_root);
                command_line_root = NULL;
                javan_free(command_line_wide_root);
                command_line_wide_root = NULL;
                if (cwd_wide_root != NULL) {
                    javan_free(cwd_wide_root);
                    cwd_wide_root = NULL;
                }
                javan_root_frame_pop(roots);
                return javan_process_result_new(127, "", "process cleanup setup failed");
            }
            STARTUPINFOW startup;
            PROCESS_INFORMATION process;
            memset(&startup, 0, sizeof(startup));
            memset(&process, 0, sizeof(process));
            startup.cb = sizeof(startup);
            startup.dwFlags = STARTF_USESTDHANDLES;
            startup.hStdInput = GetStdHandle(STD_INPUT_HANDLE);
            startup.hStdOutput = stdout_handle;
            startup.hStdError = stderr_handle;
            BOOL process_started = CreateProcessW(
                NULL,
                command_line_wide,
                NULL,
                NULL,
                TRUE,
                CREATE_SUSPENDED,
                NULL,
                cwd_wide,
                &startup,
                &process
            );
            javan_free(command_line_root);
            command_line_root = NULL;
            javan_free(command_line_wide_root);
            command_line_wide_root = NULL;
            if (cwd_wide_root != NULL) {
                javan_free(cwd_wide_root);
                cwd_wide_root = NULL;
            }
            javan_root_frame_pop(roots);
            CloseHandle(stdout_handle);
            CloseHandle(stderr_handle);
            if (process_started == 0) {
                CloseHandle(job);
                DeleteFileW(stdout_path);
                DeleteFileW(stderr_path);
                return javan_process_result_new(127, "", "process start failed");
            }
            if (AssignProcessToJobObject(job, process.hProcess) == 0) {
                TerminateProcess(process.hProcess, 127);
                WaitForSingleObject(process.hProcess, INFINITE);
                CloseHandle(process.hThread);
                CloseHandle(process.hProcess);
                CloseHandle(job);
                DeleteFileW(stdout_path);
                DeleteFileW(stderr_path);
                return javan_process_result_new(127, "", "process cleanup setup failed");
            }
            if (ResumeThread(process.hThread) == (DWORD) -1) {
                TerminateJobObject(job, 127);
                WaitForSingleObject(process.hProcess, INFINITE);
                CloseHandle(process.hThread);
                CloseHandle(process.hProcess);
                CloseHandle(job);
                DeleteFileW(stdout_path);
                DeleteFileW(stderr_path);
                return javan_process_result_new(127, "", "process cleanup setup failed");
            }
            long long timeout = timeout_millis <= 0 ? 300000LL : timeout_millis;
            long long wait_started = javan_system_current_time_millis();
            DWORD waited = WAIT_TIMEOUT;
            int timed_out = 0;
            int interrupted = 0;
            while (waited == WAIT_TIMEOUT) {
                if (javan_thread_current_interrupted_peek() != 0) {
                    (void) javan_thread_interrupted();
                    interrupted = 1;
                    break;
                }
                long long elapsed = javan_system_current_time_millis() - wait_started;
                if (elapsed >= timeout) {
                    timed_out = 1;
                    break;
                }
                long long remaining = timeout - elapsed;
                DWORD slice = remaining > 10LL ? 10U : (DWORD) remaining;
                waited = WaitForSingleObject(process.hProcess, slice);
            }
            int wait_failed = waited != WAIT_OBJECT_0 && timed_out == 0 && interrupted == 0;
            if (timed_out != 0 || wait_failed != 0 || interrupted != 0) {
                if (TerminateJobObject(job, 124) == 0) {
                    TerminateProcess(process.hProcess, 124);
                }
                WaitForSingleObject(process.hProcess, INFINITE);
            }
            DWORD status = 127;
            if (GetExitCodeProcess(process.hProcess, &status) == 0) {
                status = 127;
            }
            CloseHandle(process.hThread);
            CloseHandle(process.hProcess);
            CloseHandle(job);
            char* stdout_text = javan_windows_process_file_text(stdout_path);
            void** stdout_roots[] = {
                (void**) &stdout_text
            };
            javan_root_frame_push(stdout_roots, 1);
            char* stderr_text = javan_windows_process_file_text(stderr_path);
            javan_root_frame_pop(stdout_roots);
            DeleteFileW(stdout_path);
            DeleteFileW(stderr_path);
            int exit_code = status > INT_MAX ? 127 : (int) status;
            javan_process_result* result = interrupted != 0
                ? javan_process_result_new(125, stdout_text, "Interrupted while running process")
                : timed_out != 0
                ? javan_process_result_new(124, stdout_text, "Timed out")
                : wait_failed != 0
                    ? javan_process_result_new(127, stdout_text, "process wait failed")
                    : javan_process_result_new(exit_code, stdout_text, stderr_text);
            javan_free(stdout_text);
            javan_free(stderr_text);
            return result;
        }
        #endif

        void* javan_process_run(void* cwd, void* command_value, long long timeout_millis) {
            #if defined(_WIN32)
            return javan_windows_process_run(cwd, command_value, timeout_millis);
            #else
            javan_object_list* command = javan_list_checked(command_value);
            if (command->length <= 0) {
                return javan_process_result_new(127, "", "empty command");
            }
            void* cwd_root = cwd;
            void* command_root = command_value;
            void** javan_process_command_roots[] = {
                (void**) &cwd_root,
                (void**) &command_root
            };
            javan_root_frame_push(javan_process_command_roots, 2);
            char** argv = (char**) javan_alloc((unsigned long) (command->length + 1) * sizeof(char*));
            for (int index = 0; index < command->length; index++) {
                argv[index] = (char*) command->values[index];
                if (argv[index] == NULL) {
                    argv[index] = "";
                }
            }
            argv[command->length] = NULL;
            javan_root_frame_pop(javan_process_command_roots);

            FILE* stdout_file = tmpfile();
            FILE* stderr_file = tmpfile();
            if (stdout_file == NULL || stderr_file == NULL) {
                if (stdout_file != NULL) {
                    fclose(stdout_file);
                }
                if (stderr_file != NULL) {
                    fclose(stderr_file);
                }
                javan_free(argv);
                return javan_process_result_new(127, "", "process output capture failed");
            }
            javan_native_resource_frame stdout_resource;
            javan_native_resource_frame stderr_resource;
            javan_native_resource_push(&stdout_resource, stdout_file, javan_native_file_cleanup);
            javan_native_resource_push(&stderr_resource, stderr_file, javan_native_file_cleanup);
            int stdout_fd = fileno(stdout_file);
            int stderr_fd = fileno(stderr_file);
            pid_t child = fork();
            if (child < 0) {
                javan_native_resource_pop(&stderr_resource);
                fclose(stderr_file);
                javan_native_resource_pop(&stdout_resource);
                fclose(stdout_file);
                javan_free(argv);
                return javan_process_result_new(127, "", "process fork failed");
            }
            if (child == 0) {
                /* Establish the cleanup group before any user command can run. */
                if (setpgid(0, 0) != 0 && getpgrp() != getpid()) {
                    const char error[] = "process cleanup setup failed";
                    (void) write(stderr_fd, error, sizeof(error) - 1);
                    _exit(127);
                }
                if (cwd != NULL && chdir((const char*) cwd) != 0) {
                    _exit(127);
                }
                dup2(stdout_fd, STDOUT_FILENO);
                dup2(stderr_fd, STDERR_FILENO);
                execvp(argv[0], argv);
                _exit(127);
            }

            int status = 0;
            int completed = 0;
            long long started = javan_system_current_time_millis();
            long long timeout = timeout_millis <= 0 ? 300000LL : timeout_millis;
            while (completed == 0) {
                pid_t waited = waitpid(child, &status, WNOHANG);
                if (waited == child) {
                    completed = 1;
                    break;
                }
                if (waited < 0) {
                    if (errno == EINTR) {
                        continue;
                    }
                    status = 127 << 8;
                    completed = 1;
                    break;
                }
                int interrupted = javan_thread_current_interrupted_peek() != 0;
                int timed_out = javan_system_current_time_millis() - started >= timeout;
                if (timed_out != 0 || interrupted != 0) {
                    if (interrupted != 0) {
                        (void) javan_thread_interrupted();
                    }
                    if (kill(-child, SIGTERM) != 0 && errno == ESRCH) {
                        (void) kill(child, SIGTERM);
                    }
                    long long deadline = javan_system_current_time_millis() + 1000LL;
                    int leader_reaped = 0;
                    while (leader_reaped == 0 && javan_system_current_time_millis() < deadline) {
                        pid_t terminating = waitpid(child, &status, WNOHANG);
                        if (terminating == child || (terminating < 0 && errno != EINTR)) {
                            leader_reaped = 1;
                            break;
                        }
                        javan_sleep_micros(10000UL);
                    }
                    (void) kill(-child, SIGKILL);
                    if (leader_reaped == 0) {
                        (void) kill(child, SIGKILL);
                    }
                    while (leader_reaped == 0) {
                        pid_t terminating = waitpid(child, &status, 0);
                        if (terminating == child || (terminating < 0 && errno != EINTR)) {
                            leader_reaped = 1;
                        }
                    }
                    char* stdout_text = javan_file_to_string(stdout_file);
                    javan_native_resource_pop(&stderr_resource);
                    fclose(stderr_file);
                    javan_native_resource_pop(&stdout_resource);
                    fclose(stdout_file);
                    javan_free(argv);
                    javan_process_result* result = interrupted != 0
                        ? javan_process_result_new(125, stdout_text, "Interrupted while running process")
                        : javan_process_result_new(124, stdout_text, "Timed out");
                    javan_free(stdout_text);
                    return result;
                }
                javan_sleep_micros(10000UL);
            }

            int exit_code = WIFEXITED(status) ? WEXITSTATUS(status) : 127;
            char* stdout_text = javan_file_to_string(stdout_file);
            void** javan_process_stdout_roots[] = {
                (void**) &stdout_text
            };
            javan_root_frame_push(javan_process_stdout_roots, 1);
            char* stderr_text = javan_file_to_string(stderr_file);
            javan_root_frame_pop(javan_process_stdout_roots);
            javan_native_resource_pop(&stderr_resource);
            fclose(stderr_file);
            javan_native_resource_pop(&stdout_resource);
            fclose(stdout_file);
            javan_free(argv);
            javan_process_result* result = javan_process_result_new(exit_code, stdout_text, stderr_text);
            javan_free(stdout_text);
            javan_free(stderr_text);
            return result;
            #endif
        }

        int javan_process_result_exit_code(void* value) {
            if (value == NULL) {
                javan_panic("null process result");
            }
            return ((javan_process_result*) value)->exit_code;
        }

        void* javan_process_result_stdout(void* value) {
            if (value == NULL) {
                javan_panic("null process result");
            }
            return ((javan_process_result*) value)->stdout_value;
        }

        void* javan_process_result_stderr(void* value) {
            if (value == NULL) {
                javan_panic("null process result");
            }
            return ((javan_process_result*) value)->stderr_value;
        }
        """;

    private static final String SOURCE_HEAP_ATOMIC_INTEGER = """
        void* javan_atomic_integer_new(void) {
            void* value = javan_alloc(sizeof(javan_atomic_integer_state));
            javan_atomic_integer_state* state = (javan_atomic_integer_state*) value;
            state->magic = JAVAN_ATOMIC_INTEGER_MAGIC;
            state->value = 0;
            state->reserved0 = 0;
            javan_update_runtime_allocation_kind(value, JAVAN_RUNTIME_KIND_ATOMIC_INTEGER);
            return value;
        }

        void javan_atomic_integer_init(void* value, int initial_value) {
            javan_runtime_lock_enter();
            javan_atomic_integer_state* state = javan_atomic_integer_checked(value);
            state->value = initial_value;
            javan_runtime_lock_leave();
        }

        int javan_atomic_integer_get(void* value) {
            javan_runtime_lock_enter();
            int result = javan_atomic_integer_checked(value)->value;
            javan_runtime_lock_leave();
            return result;
        }

        void javan_atomic_integer_set(void* value, int next_value) {
            javan_runtime_lock_enter();
            javan_atomic_integer_checked(value)->value = next_value;
            javan_runtime_lock_leave();
        }

        int javan_atomic_integer_get_and_increment(void* value) {
            javan_runtime_lock_enter();
            javan_atomic_integer_state* state = javan_atomic_integer_checked(value);
            int current = state->value;
            state->value = current == INT_MAX ? INT_MIN : current + 1;
            javan_runtime_lock_leave();
            return current;
        }

        int javan_atomic_integer_increment_and_get(void* value) {
            javan_runtime_lock_enter();
            javan_atomic_integer_state* state = javan_atomic_integer_checked(value);
            state->value = state->value == INT_MAX ? INT_MIN : state->value + 1;
            int result = state->value;
            javan_runtime_lock_leave();
            return result;
        }

        int javan_atomic_integer_decrement_and_get(void* value) {
            javan_runtime_lock_enter();
            javan_atomic_integer_state* state = javan_atomic_integer_checked(value);
            state->value = state->value == INT_MIN ? INT_MAX : state->value - 1;
            int result = state->value;
            javan_runtime_lock_leave();
            return result;
        }

        int javan_atomic_integer_add_java(void* value, int delta, int return_previous) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_runtime_lock_enter();
            javan_atomic_integer_state* state = javan_atomic_integer_checked(value);
            int previous = state->value;
            state->value = javan_int_add_wrapping(previous, delta);
            int result = return_previous ? previous : state->value;
            javan_runtime_lock_leave();
            return result;
        }

        void* javan_atomic_boolean_new(void) {
            void* value = javan_alloc(sizeof(javan_atomic_boolean_state));
            javan_atomic_boolean_state* state = (javan_atomic_boolean_state*) value;
            state->magic = JAVAN_ATOMIC_BOOLEAN_MAGIC;
            state->value = 0;
            state->reserved0 = 0;
            state->reserved1 = 0;
            javan_update_runtime_allocation_kind(value, JAVAN_RUNTIME_KIND_ATOMIC_BOOLEAN);
            return value;
        }

        void javan_atomic_boolean_init(void* value, int initial_value) {
            javan_runtime_lock_enter();
            javan_atomic_boolean_state* state = javan_atomic_boolean_checked(value);
            state->value = initial_value == 0 ? 0 : 1;
            javan_runtime_lock_leave();
        }

        int javan_atomic_boolean_get(void* value) {
            javan_runtime_lock_enter();
            int result = javan_atomic_boolean_checked(value)->value;
            javan_runtime_lock_leave();
            return result;
        }

        void javan_atomic_boolean_set(void* value, int next_value) {
            javan_runtime_lock_enter();
            javan_atomic_boolean_checked(value)->value = next_value == 0 ? 0 : 1;
            javan_runtime_lock_leave();
        }

        void* javan_atomic_reference_new(void) {
            void* value = javan_alloc(sizeof(javan_atomic_reference_state));
            javan_atomic_reference_state* state = (javan_atomic_reference_state*) value;
            state->magic = JAVAN_ATOMIC_REFERENCE_MAGIC;
            state->value_is_managed = 0;
            state->value = NULL;
            javan_update_runtime_allocation_kind(value, JAVAN_RUNTIME_KIND_ATOMIC_REFERENCE);
            return value;
        }

        static void javan_atomic_reference_store(javan_atomic_reference_state* state, void* next_value) {
            state->value = next_value;
            state->value_is_managed = next_value != NULL && javan_find_allocation_locked(next_value, NULL) != NULL;
        }

        void javan_atomic_reference_init(void* value, void* initial_value) {
            javan_runtime_lock_enter();
            javan_atomic_reference_state* state = javan_atomic_reference_checked(value);
            javan_atomic_reference_store(state, initial_value);
            javan_runtime_lock_leave();
        }

        void* javan_atomic_reference_get(void* value) {
            javan_runtime_lock_enter();
            void* result = javan_atomic_reference_checked(value)->value;
            javan_runtime_lock_leave();
            return result;
        }

        int javan_atomic_reference_compare_and_set(void* value, void* expected_value, void* next_value) {
            javan_runtime_lock_enter();
            javan_atomic_reference_state* state = javan_atomic_reference_checked(value);
            int result = 0;
            if (state->value == expected_value) {
                javan_atomic_reference_store(state, next_value);
                result = 1;
            }
            javan_runtime_lock_leave();
            return result;
        }

        void javan_atomic_reference_set(void* value, void* next_value) {
            javan_runtime_lock_enter();
            javan_atomic_reference_state* state = javan_atomic_reference_checked(value);
            javan_atomic_reference_store(state, next_value);
            javan_runtime_lock_leave();
        }

        void javan_atomic_long_init(void* value, long long initial_value) {
            javan_runtime_lock_enter();
            javan_atomic_long_state* state = javan_atomic_long_checked(value);
            state->value = initial_value;
            javan_runtime_lock_leave();
        }

        long long javan_atomic_long_get(void* value) {
            javan_runtime_lock_enter();
            long long result = javan_atomic_long_checked(value)->value;
            javan_runtime_lock_leave();
            return result;
        }

        void javan_atomic_long_set(void* value, long long next_value) {
            javan_runtime_lock_enter();
            javan_atomic_long_checked(value)->value = next_value;
            javan_runtime_lock_leave();
        }

        long long javan_atomic_long_increment_and_get(void* value) {
            javan_runtime_lock_enter();
            javan_atomic_long_state* state = javan_atomic_long_checked(value);
            state->value = state->value == LLONG_MAX ? LLONG_MIN : state->value + 1LL;
            long long result = state->value;
            javan_runtime_lock_leave();
            return result;
        }

        long long javan_atomic_long_decrement_and_get(void* value) {
            javan_runtime_lock_enter();
            javan_atomic_long_state* state = javan_atomic_long_checked(value);
            state->value = state->value == LLONG_MIN ? LLONG_MAX : state->value - 1LL;
            long long result = state->value;
            javan_runtime_lock_leave();
            return result;
        }

        long long javan_atomic_long_add_java(void* value, long long delta, int return_previous) {
            if (value == NULL) {
                javan_pending_throw("java/lang/NullPointerException", NULL, NULL, NULL, NULL, -1, -1, NULL);
                return 0;
            }
            javan_runtime_lock_enter();
            javan_atomic_long_state* state = javan_atomic_long_checked(value);
            long long previous = state->value;
            state->value = javan_long_add_wrapping(previous, delta);
            long long result = return_previous ? previous : state->value;
            javan_runtime_lock_leave();
            return result;
        }
        """;

    private static final String SOURCE_C_ABI_OBJECT_HANDLES = """
        static JavanObjectHandle* javan_object_handle_checked(JavanObjectHandle* handle) {
            if (handle == NULL) {
                return NULL;
            }
            JavanObjectHandle* current = javan_object_handles;
            while (current != NULL) {
                if (current == handle) {
                    return handle;
                }
                current = current->next;
            }
            javan_panic("invalid Javan object handle");
            return NULL;
        }

        JavanObjectHandle* javan_object_handle_new(void* value) {
            if (value == NULL) {
                return NULL;
            }
            JavanObjectHandle* handle = (JavanObjectHandle*) calloc(1, sizeof(JavanObjectHandle));
            if (handle == NULL) {
                javan_panic("out of memory creating Javan object handle");
            }
            handle->value = value;
            handle->references = 1;
            javan_runtime_lock_enter();
            handle->next = javan_object_handles;
            javan_object_handles = handle;
            javan_runtime_lock_leave();
            return handle;
        }

        void* javan_object_handle_value(JavanObjectHandle* handle) {
            if (handle == NULL) {
                return NULL;
            }
            javan_runtime_lock_enter();
            void* value = javan_object_handle_checked(handle)->value;
            javan_runtime_lock_leave();
            return value;
        }

        void javan_object_handle_retain(JavanObjectHandle* handle) {
            if (handle == NULL) {
                return;
            }
            javan_runtime_lock_enter();
            JavanObjectHandle* checked = javan_object_handle_checked(handle);
            if (checked->references == 0) {
                javan_panic("Javan object handle reference underflow");
            }
            checked->references++;
            javan_runtime_lock_leave();
        }

        void javan_object_handle_release(JavanObjectHandle* handle) {
            if (handle == NULL) {
                return;
            }
            javan_runtime_lock_enter();
            JavanObjectHandle* checked = javan_object_handle_checked(handle);
            if (checked->references == 0) {
                javan_panic("Javan object handle reference underflow");
            }
            checked->references--;
            if (checked->references == 0) {
                JavanObjectHandle** cursor = &javan_object_handles;
                while (*cursor != checked) {
                    cursor = &(*cursor)->next;
                }
                *cursor = checked->next;
                free(checked);
            }
            javan_runtime_lock_leave();
        }

        static void javan_object_handle_cleanup_all(void) {
            JavanObjectHandle* current = javan_object_handles;
            javan_object_handles = NULL;
            while (current != NULL) {
                JavanObjectHandle* next = current->next;
                free(current);
                current = next;
            }
        }

        static void javan_gc_mark_object_handles(void) {
            for (JavanObjectHandle* current = javan_object_handles; current != NULL; current = current->next) {
                javan_gc_mark_value(current->value);
            }
        }
        """;

    private RuntimeSourceMemorySections() {
    }

    private static String platformThrowableHierarchy() {
        final StringBuilder source = new StringBuilder("""
            static const char* javan_platform_throwable_parent(const char* throwable_type) {
                if (throwable_type == NULL || strcmp(throwable_type, "java/lang/Throwable") == 0) {
                    return "";
                }
            """);
        for (final JdkCallSupport.PlatformThrowableParent edge : JdkCallSupport.platformThrowableParents()) {
            source.append("    if (strcmp(throwable_type, \"")
                .append(edge.type())
                .append("\") == 0) {\n")
                .append("        return \"")
                .append(edge.parent())
                .append("\";\n")
                .append("    }\n");
        }
        source.append("""
                return "";
            }

            """);
        return source.toString();
    }

    static String heap() {
        String result = SOURCE_HEAP_HEAD;
        result = result + SOURCE_HEAP_TAIL_A;
        result = result + SOURCE_HEAP_BOXED_CLASSES;
        return result;
    }

    static String heapAlloc() {
        String result = SOURCE_HEAP_ALLOC_HEAD;
        result = result + SOURCE_HEAP_TAIL_B;
        result = result + SOURCE_HEAP_TAIL_C;
        result = result + SOURCE_HEAP_ALLOC_CLASSES;
        result = result + SOURCE_HEAP_ALLOC_METHODS;
        result = result + SOURCE_HEAP_ALLOC_EXECUTOR;
        result = result + SOURCE_HEAP_ALLOC_DATE_TIME;
        result = result + platformThrowableHierarchy();
        result = result + SOURCE_HEAP_ALLOC_TAIL;
        result = result + SOURCE_HEAP_ALLOC_EXCEPTIONS;
        result = result + SOURCE_HEAP_ALLOC_SCHEDULE_FIXED_DELAY;
        result = result + SOURCE_HEAP_ALLOC_TAIL_CONTINUED;
        result = result + SOURCE_HEAP_ATOMIC_INTEGER;
        return result;
    }

    static String arrays() {
        String result = SOURCE_ARRAYS;
        result = result + SOURCE_BASE64;
        result = result + SOURCE_ARRAYS_TAIL;
        result = result + Unicode16CaseFold.SOURCE;
        result = result + SOURCE_ARRAYS_TAIL_STRINGS;
        result = result + SOURCE_STRING_ROOTING;
        return result;
    }

    static String collections() {
        String result = SOURCE_COLLECTIONS_HEAD;
        result = result + SOURCE_RECORD_SHAPES;
        result = result + SOURCE_COLLECTIONS_HEAD_CONTINUED;
        result = result + SOURCE_COLLECTIONS_REMOVAL;
        result = result + SOURCE_COLLECTIONS_TAIL;
        result = result + SOURCE_COLLECTIONS_TAIL_CONTINUED;
        result = result + SOURCE_COLLECTIONS_PROCESS;
        result = result + SOURCE_C_ABI_OBJECT_HANDLES;
        return result;
    }
}
