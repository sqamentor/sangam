--
-- PostgreSQL database dump
--

\restrict ezzcOdxa8mm7vFG9h8DybI8uS6gemGUGAcX2el72fpjXV5uqzHvhbuVffxxjyd0

-- Dumped from database version 17.12 (Debian 17.12-1.pgdg13+1)
-- Dumped by pg_dump version 17.12 (Debian 17.12-1.pgdg13+1)

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: act_ge_bytearray; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ge_bytearray (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    name_ character varying(255),
    deployment_id_ character varying(64),
    bytes_ bytea,
    generated_ boolean,
    tenant_id_ character varying(64),
    type_ integer,
    create_time_ timestamp without time zone,
    root_proc_inst_id_ character varying(64),
    removal_time_ timestamp without time zone
);


--
-- Name: act_ge_property; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ge_property (
    name_ character varying(64) NOT NULL,
    value_ character varying(300),
    rev_ integer
);


--
-- Name: act_ge_schema_log; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ge_schema_log (
    id_ character varying(64) NOT NULL,
    timestamp_ timestamp without time zone,
    version_ character varying(255)
);


--
-- Name: act_hi_actinst; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_actinst (
    id_ character varying(64) NOT NULL,
    parent_act_inst_id_ character varying(64),
    proc_def_key_ character varying(255),
    proc_def_id_ character varying(64) NOT NULL,
    root_proc_inst_id_ character varying(64),
    proc_inst_id_ character varying(64) NOT NULL,
    execution_id_ character varying(64) NOT NULL,
    act_id_ character varying(255) NOT NULL,
    task_id_ character varying(64),
    call_proc_inst_id_ character varying(64),
    call_case_inst_id_ character varying(64),
    act_name_ character varying(255),
    act_type_ character varying(255) NOT NULL,
    assignee_ character varying(255),
    start_time_ timestamp without time zone NOT NULL,
    end_time_ timestamp without time zone,
    duration_ bigint,
    act_inst_state_ integer,
    sequence_counter_ bigint,
    tenant_id_ character varying(64),
    removal_time_ timestamp without time zone
);


--
-- Name: act_hi_attachment; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_attachment (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    user_id_ character varying(255),
    name_ character varying(255),
    description_ character varying(4000),
    type_ character varying(255),
    task_id_ character varying(64),
    root_proc_inst_id_ character varying(64),
    proc_inst_id_ character varying(64),
    url_ character varying(4000),
    content_id_ character varying(64),
    tenant_id_ character varying(64),
    create_time_ timestamp without time zone,
    removal_time_ timestamp without time zone
);


--
-- Name: act_hi_batch; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_batch (
    id_ character varying(64) NOT NULL,
    type_ character varying(255),
    total_jobs_ integer,
    jobs_per_seed_ integer,
    invocations_per_job_ integer,
    seed_job_def_id_ character varying(64),
    monitor_job_def_id_ character varying(64),
    batch_job_def_id_ character varying(64),
    tenant_id_ character varying(64),
    create_user_id_ character varying(255),
    start_time_ timestamp without time zone NOT NULL,
    end_time_ timestamp without time zone,
    removal_time_ timestamp without time zone,
    exec_start_time_ timestamp without time zone
);


--
-- Name: act_hi_caseactinst; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_caseactinst (
    id_ character varying(64) NOT NULL,
    parent_act_inst_id_ character varying(64),
    case_def_id_ character varying(64) NOT NULL,
    case_inst_id_ character varying(64) NOT NULL,
    case_act_id_ character varying(255) NOT NULL,
    task_id_ character varying(64),
    call_proc_inst_id_ character varying(64),
    call_case_inst_id_ character varying(64),
    case_act_name_ character varying(255),
    case_act_type_ character varying(255),
    create_time_ timestamp without time zone NOT NULL,
    end_time_ timestamp without time zone,
    duration_ bigint,
    state_ integer,
    required_ boolean,
    tenant_id_ character varying(64)
);


--
-- Name: act_hi_caseinst; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_caseinst (
    id_ character varying(64) NOT NULL,
    case_inst_id_ character varying(64) NOT NULL,
    business_key_ character varying(255),
    case_def_id_ character varying(64) NOT NULL,
    create_time_ timestamp without time zone NOT NULL,
    close_time_ timestamp without time zone,
    duration_ bigint,
    state_ integer,
    create_user_id_ character varying(255),
    super_case_instance_id_ character varying(64),
    super_process_instance_id_ character varying(64),
    tenant_id_ character varying(64)
);


--
-- Name: act_hi_comment; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_comment (
    id_ character varying(64) NOT NULL,
    type_ character varying(255),
    time_ timestamp without time zone NOT NULL,
    user_id_ character varying(255),
    task_id_ character varying(64),
    root_proc_inst_id_ character varying(64),
    proc_inst_id_ character varying(64),
    action_ character varying(255),
    message_ character varying(4000),
    full_msg_ bytea,
    tenant_id_ character varying(64),
    removal_time_ timestamp without time zone,
    rev_ integer DEFAULT 1 NOT NULL
);


--
-- Name: act_hi_dec_in; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_dec_in (
    id_ character varying(64) NOT NULL,
    dec_inst_id_ character varying(64) NOT NULL,
    clause_id_ character varying(64),
    clause_name_ character varying(255),
    var_type_ character varying(100),
    bytearray_id_ character varying(64),
    double_ double precision,
    long_ bigint,
    text_ character varying(4000),
    text2_ character varying(4000),
    tenant_id_ character varying(64),
    create_time_ timestamp without time zone,
    root_proc_inst_id_ character varying(64),
    removal_time_ timestamp without time zone
);


--
-- Name: act_hi_dec_out; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_dec_out (
    id_ character varying(64) NOT NULL,
    dec_inst_id_ character varying(64) NOT NULL,
    clause_id_ character varying(64),
    clause_name_ character varying(255),
    rule_id_ character varying(64),
    rule_order_ integer,
    var_name_ character varying(255),
    var_type_ character varying(100),
    bytearray_id_ character varying(64),
    double_ double precision,
    long_ bigint,
    text_ character varying(4000),
    text2_ character varying(4000),
    tenant_id_ character varying(64),
    create_time_ timestamp without time zone,
    root_proc_inst_id_ character varying(64),
    removal_time_ timestamp without time zone
);


--
-- Name: act_hi_decinst; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_decinst (
    id_ character varying(64) NOT NULL,
    dec_def_id_ character varying(64) NOT NULL,
    dec_def_key_ character varying(255) NOT NULL,
    dec_def_name_ character varying(255),
    proc_def_key_ character varying(255),
    proc_def_id_ character varying(64),
    proc_inst_id_ character varying(64),
    case_def_key_ character varying(255),
    case_def_id_ character varying(64),
    case_inst_id_ character varying(64),
    act_inst_id_ character varying(64),
    act_id_ character varying(255),
    eval_time_ timestamp without time zone NOT NULL,
    removal_time_ timestamp without time zone,
    collect_value_ double precision,
    user_id_ character varying(255),
    root_dec_inst_id_ character varying(64),
    root_proc_inst_id_ character varying(64),
    dec_req_id_ character varying(64),
    dec_req_key_ character varying(255),
    tenant_id_ character varying(64)
);


--
-- Name: act_hi_detail; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_detail (
    id_ character varying(64) NOT NULL,
    type_ character varying(255) NOT NULL,
    proc_def_key_ character varying(255),
    proc_def_id_ character varying(64),
    root_proc_inst_id_ character varying(64),
    proc_inst_id_ character varying(64),
    execution_id_ character varying(64),
    case_def_key_ character varying(255),
    case_def_id_ character varying(64),
    case_inst_id_ character varying(64),
    case_execution_id_ character varying(64),
    task_id_ character varying(64),
    act_inst_id_ character varying(64),
    var_inst_id_ character varying(64),
    name_ character varying(255) NOT NULL,
    var_type_ character varying(64),
    rev_ integer,
    time_ timestamp without time zone NOT NULL,
    bytearray_id_ character varying(64),
    double_ double precision,
    long_ bigint,
    text_ character varying(4000),
    text2_ character varying(4000),
    sequence_counter_ bigint,
    tenant_id_ character varying(64),
    operation_id_ character varying(64),
    removal_time_ timestamp without time zone,
    initial_ boolean
);


--
-- Name: act_hi_ext_task_log; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_ext_task_log (
    id_ character varying(64) NOT NULL,
    timestamp_ timestamp without time zone NOT NULL,
    ext_task_id_ character varying(64) NOT NULL,
    retries_ integer,
    topic_name_ character varying(255),
    worker_id_ character varying(255),
    priority_ bigint DEFAULT 0 NOT NULL,
    error_msg_ character varying(4000),
    error_details_id_ character varying(64),
    act_id_ character varying(255),
    act_inst_id_ character varying(64),
    execution_id_ character varying(64),
    proc_inst_id_ character varying(64),
    root_proc_inst_id_ character varying(64),
    proc_def_id_ character varying(64),
    proc_def_key_ character varying(255),
    tenant_id_ character varying(64),
    state_ integer,
    removal_time_ timestamp without time zone
);


--
-- Name: act_hi_identitylink; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_identitylink (
    id_ character varying(64) NOT NULL,
    timestamp_ timestamp without time zone NOT NULL,
    type_ character varying(255),
    user_id_ character varying(255),
    group_id_ character varying(255),
    task_id_ character varying(64),
    root_proc_inst_id_ character varying(64),
    proc_def_id_ character varying(64),
    operation_type_ character varying(64),
    assigner_id_ character varying(64),
    proc_def_key_ character varying(255),
    tenant_id_ character varying(64),
    removal_time_ timestamp without time zone
);


--
-- Name: act_hi_incident; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_incident (
    id_ character varying(64) NOT NULL,
    proc_def_key_ character varying(255),
    proc_def_id_ character varying(64),
    root_proc_inst_id_ character varying(64),
    proc_inst_id_ character varying(64),
    execution_id_ character varying(64),
    create_time_ timestamp without time zone NOT NULL,
    end_time_ timestamp without time zone,
    incident_msg_ character varying(4000),
    incident_type_ character varying(255) NOT NULL,
    activity_id_ character varying(255),
    failed_activity_id_ character varying(255),
    cause_incident_id_ character varying(64),
    root_cause_incident_id_ character varying(64),
    configuration_ character varying(255),
    history_configuration_ character varying(255),
    incident_state_ integer,
    tenant_id_ character varying(64),
    job_def_id_ character varying(64),
    annotation_ character varying(4000),
    removal_time_ timestamp without time zone
);


--
-- Name: act_hi_job_log; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_job_log (
    id_ character varying(64) NOT NULL,
    timestamp_ timestamp without time zone NOT NULL,
    job_id_ character varying(64) NOT NULL,
    job_duedate_ timestamp without time zone,
    job_retries_ integer,
    job_priority_ bigint DEFAULT 0 NOT NULL,
    job_exception_msg_ character varying(4000),
    job_exception_stack_id_ character varying(64),
    job_state_ integer,
    job_def_id_ character varying(64),
    job_def_type_ character varying(255),
    job_def_configuration_ character varying(255),
    act_id_ character varying(255),
    failed_act_id_ character varying(255),
    execution_id_ character varying(64),
    root_proc_inst_id_ character varying(64),
    process_instance_id_ character varying(64),
    process_def_id_ character varying(64),
    process_def_key_ character varying(255),
    deployment_id_ character varying(64),
    sequence_counter_ bigint,
    tenant_id_ character varying(64),
    hostname_ character varying(255),
    removal_time_ timestamp without time zone,
    batch_id_ character varying(64)
);


--
-- Name: act_hi_op_log; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_op_log (
    id_ character varying(64) NOT NULL,
    deployment_id_ character varying(64),
    proc_def_id_ character varying(64),
    proc_def_key_ character varying(255),
    root_proc_inst_id_ character varying(64),
    proc_inst_id_ character varying(64),
    execution_id_ character varying(64),
    case_def_id_ character varying(64),
    case_inst_id_ character varying(64),
    case_execution_id_ character varying(64),
    task_id_ character varying(64),
    job_id_ character varying(64),
    job_def_id_ character varying(64),
    batch_id_ character varying(64),
    user_id_ character varying(255),
    timestamp_ timestamp without time zone NOT NULL,
    operation_type_ character varying(64),
    operation_id_ character varying(64),
    entity_type_ character varying(30),
    property_ character varying(64),
    org_value_ character varying(4000),
    new_value_ character varying(4000),
    tenant_id_ character varying(64),
    removal_time_ timestamp without time zone,
    category_ character varying(64),
    external_task_id_ character varying(64),
    annotation_ character varying(4000)
);


--
-- Name: act_hi_procinst; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_procinst (
    id_ character varying(64) NOT NULL,
    proc_inst_id_ character varying(64) NOT NULL,
    business_key_ character varying(255),
    proc_def_key_ character varying(255),
    proc_def_id_ character varying(64) NOT NULL,
    start_time_ timestamp without time zone NOT NULL,
    end_time_ timestamp without time zone,
    removal_time_ timestamp without time zone,
    duration_ bigint,
    start_user_id_ character varying(255),
    start_act_id_ character varying(255),
    end_act_id_ character varying(255),
    super_process_instance_id_ character varying(64),
    root_proc_inst_id_ character varying(64),
    super_case_instance_id_ character varying(64),
    case_inst_id_ character varying(64),
    delete_reason_ character varying(4000),
    tenant_id_ character varying(64),
    state_ character varying(255),
    restarted_proc_inst_id_ character varying(64)
);


--
-- Name: act_hi_taskinst; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_taskinst (
    id_ character varying(64) NOT NULL,
    task_def_key_ character varying(255),
    proc_def_key_ character varying(255),
    proc_def_id_ character varying(64),
    root_proc_inst_id_ character varying(64),
    proc_inst_id_ character varying(64),
    execution_id_ character varying(64),
    case_def_key_ character varying(255),
    case_def_id_ character varying(64),
    case_inst_id_ character varying(64),
    case_execution_id_ character varying(64),
    act_inst_id_ character varying(64),
    name_ character varying(255),
    parent_task_id_ character varying(64),
    description_ character varying(4000),
    owner_ character varying(255),
    assignee_ character varying(255),
    start_time_ timestamp without time zone NOT NULL,
    end_time_ timestamp without time zone,
    duration_ bigint,
    delete_reason_ character varying(4000),
    priority_ integer,
    due_date_ timestamp without time zone,
    follow_up_date_ timestamp without time zone,
    tenant_id_ character varying(64),
    removal_time_ timestamp without time zone,
    task_state_ character varying(64)
);


--
-- Name: act_hi_varinst; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_hi_varinst (
    id_ character varying(64) NOT NULL,
    proc_def_key_ character varying(255),
    proc_def_id_ character varying(64),
    root_proc_inst_id_ character varying(64),
    proc_inst_id_ character varying(64),
    execution_id_ character varying(64),
    act_inst_id_ character varying(64),
    case_def_key_ character varying(255),
    case_def_id_ character varying(64),
    case_inst_id_ character varying(64),
    case_execution_id_ character varying(64),
    task_id_ character varying(64),
    name_ character varying(255) NOT NULL,
    var_type_ character varying(100),
    create_time_ timestamp without time zone,
    rev_ integer,
    bytearray_id_ character varying(64),
    double_ double precision,
    long_ bigint,
    text_ character varying(4000),
    text2_ character varying(4000),
    tenant_id_ character varying(64),
    state_ character varying(20),
    removal_time_ timestamp without time zone
);


--
-- Name: act_id_group; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_id_group (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    name_ character varying(255),
    type_ character varying(255)
);


--
-- Name: act_id_info; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_id_info (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    user_id_ character varying(64),
    type_ character varying(64),
    key_ character varying(255),
    value_ character varying(255),
    password_ bytea,
    parent_id_ character varying(255)
);


--
-- Name: act_id_membership; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_id_membership (
    user_id_ character varying(64) NOT NULL,
    group_id_ character varying(64) NOT NULL
);


--
-- Name: act_id_tenant; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_id_tenant (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    name_ character varying(255)
);


--
-- Name: act_id_tenant_member; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_id_tenant_member (
    id_ character varying(64) NOT NULL,
    tenant_id_ character varying(64) NOT NULL,
    user_id_ character varying(64),
    group_id_ character varying(64)
);


--
-- Name: act_id_user; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_id_user (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    first_ character varying(255),
    last_ character varying(255),
    email_ character varying(255),
    pwd_ character varying(255),
    salt_ character varying(255),
    lock_exp_time_ timestamp without time zone,
    attempts_ integer,
    picture_id_ character varying(64)
);


--
-- Name: act_re_camformdef; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_re_camformdef (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    key_ character varying(255) NOT NULL,
    version_ integer NOT NULL,
    deployment_id_ character varying(64),
    resource_name_ character varying(4000),
    tenant_id_ character varying(64)
);


--
-- Name: act_re_case_def; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_re_case_def (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    category_ character varying(255),
    name_ character varying(255),
    key_ character varying(255) NOT NULL,
    version_ integer NOT NULL,
    deployment_id_ character varying(64),
    resource_name_ character varying(4000),
    dgrm_resource_name_ character varying(4000),
    tenant_id_ character varying(64),
    history_ttl_ integer
);


--
-- Name: act_re_decision_def; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_re_decision_def (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    category_ character varying(255),
    name_ character varying(255),
    key_ character varying(255) NOT NULL,
    version_ integer NOT NULL,
    deployment_id_ character varying(64),
    resource_name_ character varying(4000),
    dgrm_resource_name_ character varying(4000),
    dec_req_id_ character varying(64),
    dec_req_key_ character varying(255),
    tenant_id_ character varying(64),
    history_ttl_ integer,
    version_tag_ character varying(64)
);


--
-- Name: act_re_decision_req_def; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_re_decision_req_def (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    category_ character varying(255),
    name_ character varying(255),
    key_ character varying(255) NOT NULL,
    version_ integer NOT NULL,
    deployment_id_ character varying(64),
    resource_name_ character varying(4000),
    dgrm_resource_name_ character varying(4000),
    tenant_id_ character varying(64)
);


--
-- Name: act_re_deployment; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_re_deployment (
    id_ character varying(64) NOT NULL,
    name_ character varying(255),
    deploy_time_ timestamp without time zone,
    source_ character varying(255),
    tenant_id_ character varying(64)
);


--
-- Name: act_re_procdef; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_re_procdef (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    category_ character varying(255),
    name_ character varying(255),
    key_ character varying(255) NOT NULL,
    version_ integer NOT NULL,
    deployment_id_ character varying(64),
    resource_name_ character varying(4000),
    dgrm_resource_name_ character varying(4000),
    has_start_form_key_ boolean,
    suspension_state_ integer,
    tenant_id_ character varying(64),
    version_tag_ character varying(64),
    history_ttl_ integer,
    startable_ boolean DEFAULT true NOT NULL
);


--
-- Name: act_ru_authorization; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_authorization (
    id_ character varying(64) NOT NULL,
    rev_ integer NOT NULL,
    type_ integer NOT NULL,
    group_id_ character varying(255),
    user_id_ character varying(255),
    resource_type_ integer NOT NULL,
    resource_id_ character varying(255),
    perms_ integer,
    removal_time_ timestamp without time zone,
    root_proc_inst_id_ character varying(64)
);


--
-- Name: act_ru_batch; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_batch (
    id_ character varying(64) NOT NULL,
    rev_ integer NOT NULL,
    type_ character varying(255),
    total_jobs_ integer,
    jobs_created_ integer,
    jobs_per_seed_ integer,
    invocations_per_job_ integer,
    seed_job_def_id_ character varying(64),
    batch_job_def_id_ character varying(64),
    monitor_job_def_id_ character varying(64),
    suspension_state_ integer,
    configuration_ character varying(255),
    tenant_id_ character varying(64),
    create_user_id_ character varying(255),
    start_time_ timestamp without time zone,
    exec_start_time_ timestamp without time zone
);


--
-- Name: act_ru_case_execution; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_case_execution (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    case_inst_id_ character varying(64),
    super_case_exec_ character varying(64),
    super_exec_ character varying(64),
    business_key_ character varying(255),
    parent_id_ character varying(64),
    case_def_id_ character varying(64),
    act_id_ character varying(255),
    prev_state_ integer,
    current_state_ integer,
    required_ boolean,
    tenant_id_ character varying(64)
);


--
-- Name: act_ru_case_sentry_part; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_case_sentry_part (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    case_inst_id_ character varying(64),
    case_exec_id_ character varying(64),
    sentry_id_ character varying(255),
    type_ character varying(255),
    source_case_exec_id_ character varying(64),
    standard_event_ character varying(255),
    source_ character varying(255),
    variable_event_ character varying(255),
    variable_name_ character varying(255),
    satisfied_ boolean,
    tenant_id_ character varying(64)
);


--
-- Name: act_ru_event_subscr; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_event_subscr (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    event_type_ character varying(255) NOT NULL,
    event_name_ character varying(255),
    execution_id_ character varying(64),
    proc_inst_id_ character varying(64),
    activity_id_ character varying(255),
    configuration_ character varying(255),
    created_ timestamp without time zone NOT NULL,
    tenant_id_ character varying(64)
);


--
-- Name: act_ru_execution; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_execution (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    root_proc_inst_id_ character varying(64),
    proc_inst_id_ character varying(64),
    business_key_ character varying(255),
    parent_id_ character varying(64),
    proc_def_id_ character varying(64),
    super_exec_ character varying(64),
    super_case_exec_ character varying(64),
    case_inst_id_ character varying(64),
    act_id_ character varying(255),
    act_inst_id_ character varying(64),
    is_active_ boolean,
    is_concurrent_ boolean,
    is_scope_ boolean,
    is_event_scope_ boolean,
    suspension_state_ integer,
    cached_ent_state_ integer,
    sequence_counter_ bigint,
    tenant_id_ character varying(64),
    proc_def_key_ character varying(255)
);


--
-- Name: act_ru_ext_task; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_ext_task (
    id_ character varying(64) NOT NULL,
    rev_ integer NOT NULL,
    worker_id_ character varying(255),
    topic_name_ character varying(255),
    retries_ integer,
    error_msg_ character varying(4000),
    error_details_id_ character varying(64),
    lock_exp_time_ timestamp without time zone,
    create_time_ timestamp without time zone,
    suspension_state_ integer,
    execution_id_ character varying(64),
    proc_inst_id_ character varying(64),
    proc_def_id_ character varying(64),
    proc_def_key_ character varying(255),
    act_id_ character varying(255),
    act_inst_id_ character varying(64),
    tenant_id_ character varying(64),
    priority_ bigint DEFAULT 0 NOT NULL,
    last_failure_log_id_ character varying(64)
);


--
-- Name: act_ru_filter; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_filter (
    id_ character varying(64) NOT NULL,
    rev_ integer NOT NULL,
    resource_type_ character varying(255) NOT NULL,
    name_ character varying(255) NOT NULL,
    owner_ character varying(255),
    query_ text NOT NULL,
    properties_ text
);


--
-- Name: act_ru_identitylink; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_identitylink (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    group_id_ character varying(255),
    type_ character varying(255),
    user_id_ character varying(255),
    task_id_ character varying(64),
    proc_def_id_ character varying(64),
    tenant_id_ character varying(64)
);


--
-- Name: act_ru_incident; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_incident (
    id_ character varying(64) NOT NULL,
    rev_ integer NOT NULL,
    incident_timestamp_ timestamp without time zone NOT NULL,
    incident_msg_ character varying(4000),
    incident_type_ character varying(255) NOT NULL,
    execution_id_ character varying(64),
    activity_id_ character varying(255),
    failed_activity_id_ character varying(255),
    proc_inst_id_ character varying(64),
    proc_def_id_ character varying(64),
    cause_incident_id_ character varying(64),
    root_cause_incident_id_ character varying(64),
    configuration_ character varying(255),
    tenant_id_ character varying(64),
    job_def_id_ character varying(64),
    annotation_ character varying(4000)
);


--
-- Name: act_ru_job; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_job (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    type_ character varying(255) NOT NULL,
    lock_exp_time_ timestamp without time zone,
    lock_owner_ character varying(255),
    exclusive_ boolean,
    execution_id_ character varying(64),
    root_proc_inst_id_ character varying(64),
    process_instance_id_ character varying(64),
    process_def_id_ character varying(64),
    process_def_key_ character varying(255),
    retries_ integer,
    exception_stack_id_ character varying(64),
    exception_msg_ character varying(4000),
    failed_act_id_ character varying(255),
    duedate_ timestamp without time zone,
    repeat_ character varying(255),
    repeat_offset_ bigint DEFAULT 0,
    handler_type_ character varying(255),
    handler_cfg_ character varying(4000),
    deployment_id_ character varying(64),
    suspension_state_ integer DEFAULT 1 NOT NULL,
    job_def_id_ character varying(64),
    priority_ bigint DEFAULT 0 NOT NULL,
    sequence_counter_ bigint,
    tenant_id_ character varying(64),
    create_time_ timestamp without time zone,
    last_failure_log_id_ character varying(64),
    batch_id_ character varying(64)
);


--
-- Name: act_ru_jobdef; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_jobdef (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    proc_def_id_ character varying(64),
    proc_def_key_ character varying(255),
    act_id_ character varying(255),
    job_type_ character varying(255) NOT NULL,
    job_configuration_ character varying(255),
    suspension_state_ integer,
    job_priority_ bigint,
    tenant_id_ character varying(64),
    deployment_id_ character varying(64)
);


--
-- Name: act_ru_meter_log; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_meter_log (
    id_ character varying(64) NOT NULL,
    name_ character varying(64) NOT NULL,
    reporter_ character varying(255),
    value_ bigint,
    timestamp_ timestamp without time zone,
    milliseconds_ bigint DEFAULT 0
);


--
-- Name: act_ru_task; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_task (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    execution_id_ character varying(64),
    proc_inst_id_ character varying(64),
    proc_def_id_ character varying(64),
    case_execution_id_ character varying(64),
    case_inst_id_ character varying(64),
    case_def_id_ character varying(64),
    name_ character varying(255),
    parent_task_id_ character varying(64),
    description_ character varying(4000),
    task_def_key_ character varying(255),
    owner_ character varying(255),
    assignee_ character varying(255),
    delegation_ character varying(64),
    priority_ integer,
    create_time_ timestamp without time zone,
    last_updated_ timestamp without time zone,
    due_date_ timestamp without time zone,
    follow_up_date_ timestamp without time zone,
    suspension_state_ integer,
    tenant_id_ character varying(64),
    task_state_ character varying(64)
);


--
-- Name: act_ru_task_meter_log; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_task_meter_log (
    id_ character varying(64) NOT NULL,
    assignee_hash_ bigint,
    timestamp_ timestamp without time zone
);


--
-- Name: act_ru_variable; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.act_ru_variable (
    id_ character varying(64) NOT NULL,
    rev_ integer,
    type_ character varying(255) NOT NULL,
    name_ character varying(255) NOT NULL,
    execution_id_ character varying(64),
    proc_inst_id_ character varying(64),
    proc_def_id_ character varying(64),
    case_execution_id_ character varying(64),
    case_inst_id_ character varying(64),
    task_id_ character varying(64),
    batch_id_ character varying(64),
    bytearray_id_ character varying(64),
    double_ double precision,
    long_ bigint,
    text_ character varying(4000),
    text2_ character varying(4000),
    var_scope_ character varying(64),
    sequence_counter_ bigint,
    is_concurrent_local_ boolean,
    tenant_id_ character varying(64)
);


--
-- Name: ai_agent_approval; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ai_agent_approval (
    approval_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    run_id character varying(64) NOT NULL,
    tool_call_id character varying(255) NOT NULL,
    tool_name character varying(255) NOT NULL,
    args_json text NOT NULL,
    args_hash character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    requested_by character varying(255) NOT NULL,
    decided_by character varying(255),
    reason text,
    created_at timestamp with time zone NOT NULL,
    decided_at timestamp with time zone
);


--
-- Name: ai_agent_run; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ai_agent_run (
    run_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    agent_key character varying(255) NOT NULL,
    agent_version integer NOT NULL,
    state character varying(64) NOT NULL,
    lock_version bigint NOT NULL,
    lease_owner character varying(255),
    lease_expires_at timestamp with time zone,
    parent_run_id character varying(64),
    depth integer NOT NULL,
    steps_used integer NOT NULL,
    tokens_used bigint NOT NULL,
    root_id character varying(64) NOT NULL,
    business_key character varying(255),
    principal_id character varying(255) NOT NULL,
    definition_json text NOT NULL,
    input_text text,
    result_text text,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: ai_agent_step; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ai_agent_step (
    run_id character varying(64) NOT NULL,
    step_no integer NOT NULL,
    kind character varying(64) NOT NULL,
    payload_json text NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: ai_classification; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ai_classification (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    template_key character varying(255) NOT NULL,
    template_version integer NOT NULL,
    source_ref character varying(255),
    label character varying(255),
    confidence character varying(64),
    fields_json text NOT NULL,
    route character varying(64) NOT NULL,
    model character varying(255) NOT NULL,
    corrected_label character varying(255),
    corrected_by character varying(255),
    created_at timestamp with time zone NOT NULL,
    status character varying(64) DEFAULT 'PENDING'::character varying NOT NULL,
    reviewed_by character varying(255),
    reviewed_at timestamp with time zone
);


--
-- Name: ai_draft; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ai_draft (
    draft_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    content text NOT NULL,
    validation text NOT NULL,
    prompt text NOT NULL,
    prompt_hash character varying(64) NOT NULL,
    content_hash character varying(64) NOT NULL,
    model character varying(255) NOT NULL,
    created_by character varying(255) NOT NULL,
    reviewed_by character varying(255),
    review_note text,
    created_at timestamp with time zone NOT NULL,
    reviewed_at timestamp with time zone,
    package_id character varying(255)
);


--
-- Name: ai_kb_chunk; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ai_kb_chunk (
    tenant_id character varying(64) NOT NULL,
    kb_key character varying(255) NOT NULL,
    version integer NOT NULL,
    id character varying(255) NOT NULL,
    document_id character varying(255) NOT NULL,
    doc_version character varying(64),
    seq integer NOT NULL,
    text_value text NOT NULL,
    embedding bytea NOT NULL,
    ocr_transcript_id character varying(64)
);


--
-- Name: ai_kb_version; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ai_kb_version (
    tenant_id character varying(64) NOT NULL,
    kb_key character varying(255) NOT NULL,
    version integer NOT NULL,
    state character varying(64) NOT NULL,
    model character varying(255) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    metadata_json text,
    retire_reason text,
    retired_by character varying(255),
    retired_at timestamp with time zone
);


--
-- Name: ai_ocr_transcript; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ai_ocr_transcript (
    tenant_id character varying(64) NOT NULL,
    transcript_id character varying(64) NOT NULL,
    kb_key character varying(255) NOT NULL,
    kb_version integer NOT NULL,
    document_id character varying(255) NOT NULL,
    doc_version character varying(64),
    image_sha256 character varying(64) NOT NULL,
    media_type character varying(64) NOT NULL,
    engine character varying(255),
    language_codes character varying(255) NOT NULL,
    ocr_text text,
    state character varying(64) NOT NULL,
    corrected_text text,
    chunks integer,
    created_by character varying(255) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    reviewed_by character varying(255),
    reviewed_at timestamp with time zone,
    review_note text
);


--
-- Name: alarm_episode; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.alarm_episode (
    episode_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    device_id character varying(64) NOT NULL,
    sensor character varying(64) NOT NULL,
    rule_id character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    severity character varying(64),
    breach_count integer NOT NULL,
    first_breach_at timestamp with time zone,
    opened_at timestamp with time zone,
    last_no character varying(64),
    peak_value character varying(64),
    last_reading_at timestamp with time zone,
    cleared_at timestamp with time zone,
    acked_by character varying(255),
    acked_at timestamp with time zone,
    ack_note text,
    ack_due_at timestamp with time zone,
    overdue_notified_at timestamp with time zone,
    closed_at timestamp with time zone,
    close_reason character varying(64),
    reopen_count integer NOT NULL,
    last_event character varying(64),
    last_event_outcome character varying(64),
    last_event_error text,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    version bigint NOT NULL
);


--
-- Name: api_contract; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.api_contract (
    tenant_id character varying(64) NOT NULL,
    package_id character varying(64) NOT NULL,
    contract_id character varying(255) NOT NULL,
    version integer NOT NULL,
    format character varying(16) NOT NULL,
    spec_version character varying(16),
    document text NOT NULL,
    sha256 character varying(64) NOT NULL,
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: app_deployment; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.app_deployment (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    app_key character varying(255) NOT NULL,
    version integer NOT NULL,
    bundle_sha256 character varying(64) NOT NULL,
    engine_deployment_id character varying(64),
    manifest text NOT NULL,
    state character varying(64) NOT NULL,
    approved_by character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: attachment; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.attachment (
    attachment_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    root_id character varying(64),
    draft_id character varying(64),
    task_id character varying(64),
    field_path character varying(255) NOT NULL,
    uploader_principal_id character varying(255) NOT NULL,
    uploader_seat_id character varying(64),
    object_key character varying(1000) NOT NULL,
    sha256 bytea,
    size_bytes bigint NOT NULL,
    declared_mime character varying(255) NOT NULL,
    sniffed_mime character varying(255),
    state character varying(64) NOT NULL,
    scan_engine character varying(64),
    scan_result character varying(1000),
    created_at timestamp with time zone NOT NULL,
    available_at timestamp with time zone,
    records_category character varying(32)
);


--
-- Name: audit_checkpoint; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.audit_checkpoint (
    tenant_id character varying(64) NOT NULL,
    chain_id character varying(64) NOT NULL,
    up_to_seq bigint NOT NULL,
    head_hash bytea NOT NULL,
    merkle_root bytea,
    signature bytea,
    key_id character varying(64),
    created_at timestamp with time zone NOT NULL,
    exported_at timestamp with time zone,
    checkpoint_no bigint
);


--
-- Name: audit_event; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.audit_event (
    tenant_id character varying(64) NOT NULL,
    chain_id character varying(64) NOT NULL,
    seq bigint NOT NULL,
    event_id character varying(64) NOT NULL,
    event_type character varying(64) NOT NULL,
    schema_version integer NOT NULL,
    occurred_at timestamp with time zone NOT NULL,
    envelope text NOT NULL,
    payload_digest bytea NOT NULL,
    prev_hash bytea NOT NULL,
    hash bytea NOT NULL
);


--
-- Name: audit_merkle_checkpoint; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.audit_merkle_checkpoint (
    tenant_id character varying(64) NOT NULL,
    checkpoint_no bigint NOT NULL,
    window_from timestamp with time zone,
    period_end timestamp with time zone NOT NULL,
    merkle_root bytea NOT NULL,
    chains_count integer NOT NULL,
    prev_checkpoint_hash bytea,
    signed_statement text NOT NULL,
    checkpoint_hash bytea NOT NULL,
    sig_algorithm character varying(64) NOT NULL,
    key_id character varying(64) NOT NULL,
    signature bytea NOT NULL,
    created_at timestamp with time zone NOT NULL,
    exported_at timestamp with time zone,
    exported_to character varying(255)
);


--
-- Name: audit_payload; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.audit_payload (
    event_id character varying(64) NOT NULL,
    salt bytea,
    payload text,
    erased_at timestamp with time zone,
    erase_reason character varying(255)
);


--
-- Name: audit_pending; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.audit_pending (
    pending_id bigint NOT NULL,
    tenant_id character varying(64) NOT NULL,
    chain_id character varying(64) NOT NULL,
    event_type character varying(64) NOT NULL,
    payload text NOT NULL,
    recorded_at timestamp with time zone NOT NULL,
    attempts integer NOT NULL,
    last_error character varying(255)
);


--
-- Name: audit_pending_pending_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.audit_pending ALTER COLUMN pending_id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.audit_pending_pending_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: auth_condition; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.auth_condition (
    tenant_id character varying(64) NOT NULL,
    condition_id character varying(64) NOT NULL,
    resource_type character varying(64) NOT NULL,
    expression text NOT NULL
);


--
-- Name: auth_effective; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.auth_effective (
    tenant_id character varying(64) NOT NULL,
    principal_id character varying(255) NOT NULL,
    resource_type character varying(64) NOT NULL,
    resource_id character varying(255) NOT NULL,
    deny_flag smallint NOT NULL,
    perms bigint NOT NULL,
    condition_id character varying(64),
    cond_key character varying(64) NOT NULL,
    policy_version bigint NOT NULL
);


--
-- Name: auth_grant_source; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.auth_grant_source (
    tenant_id character varying(64) NOT NULL,
    principal_id character varying(255) NOT NULL,
    resource_type character varying(64) NOT NULL,
    resource_id character varying(255) NOT NULL,
    deny_flag smallint NOT NULL,
    cond_key character varying(64) NOT NULL,
    source_id character varying(255) NOT NULL,
    source_key character varying(64) NOT NULL,
    perms bigint NOT NULL
);


--
-- Name: auth_membership; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.auth_membership (
    tenant_id character varying(64) NOT NULL,
    member_id character varying(255) NOT NULL,
    principal_id character varying(255) NOT NULL,
    source_id character varying(255) NOT NULL,
    valid_from timestamp with time zone NOT NULL,
    valid_to timestamp with time zone
);


--
-- Name: auth_policy_version; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.auth_policy_version (
    tenant_id character varying(64) NOT NULL,
    policy_version bigint NOT NULL
);


--
-- Name: bil_document; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.bil_document (
    tenant_id character varying(64) NOT NULL,
    doc_type character varying(32) NOT NULL,
    doc_key character varying(255) NOT NULL,
    series_key character varying(64) NOT NULL,
    doc_number character varying(255),
    plan_json text,
    created_at timestamp with time zone NOT NULL,
    created_by character varying(255)
);


--
-- Name: bill_unverified_accrual_pause; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.bill_unverified_accrual_pause (
    tenant_id character varying(64) NOT NULL,
    payment_id character varying(64) NOT NULL,
    base_account_id character varying(64) NOT NULL,
    as_of character varying(64) NOT NULL,
    paused_from character varying(64) NOT NULL,
    ledger_id character varying(64) NOT NULL,
    period character varying(64) NOT NULL,
    line_code character varying(64) NOT NULL,
    consumer character varying(255) NOT NULL,
    stage character varying(64) NOT NULL,
    sub character varying(255),
    amount bigint NOT NULL,
    currency character varying(64) NOT NULL,
    recorded_at timestamp with time zone NOT NULL,
    resumed_at timestamp with time zone
);


--
-- Name: bill_unverified_payment; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.bill_unverified_payment (
    tenant_id character varying(64) NOT NULL,
    payment_id character varying(64) NOT NULL,
    ledger_id character varying(64) NOT NULL,
    consumer character varying(255) NOT NULL,
    office_id character varying(64) NOT NULL,
    channel character varying(64) NOT NULL,
    payment_ref character varying(255) NOT NULL,
    amount bigint NOT NULL,
    currency character varying(64) NOT NULL,
    paid_at timestamp with time zone NOT NULL,
    payer_name character varying(255),
    instrument character varying(64),
    details_json text NOT NULL,
    reason text NOT NULL,
    evidence_ref character varying(255) NOT NULL,
    policy_version character varying(64) NOT NULL,
    downstream_json text NOT NULL,
    accepted_by character varying(255) NOT NULL,
    accepted_at timestamp with time zone NOT NULL,
    state character varying(64) NOT NULL,
    version bigint NOT NULL,
    outcome_reason text,
    verification_ref character varying(255),
    resolved_by character varying(255),
    resolved_at timestamp with time zone,
    receipt_no character varying(64),
    resolution_evidence_ref character varying(255)
);


--
-- Name: cf_action_item; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_action_item (
    tenant_id character varying(64) NOT NULL,
    action_id character varying(64) NOT NULL,
    meeting_id character varying(64),
    decision_id character varying(64),
    committee_id character varying(64),
    title character varying(255) NOT NULL,
    owner_seat character varying(64),
    owner_person character varying(255),
    due_at timestamp with time zone,
    status character varying(64) NOT NULL,
    atr_text text,
    atr_by character varying(255),
    atr_at timestamp with time zone,
    verified_by character varying(255),
    verified_at timestamp with time zone,
    return_reason text,
    deadline_id character varying(64),
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL,
    row_version bigint NOT NULL
);


--
-- Name: cf_agenda_item; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_agenda_item (
    tenant_id character varying(64) NOT NULL,
    item_id character varying(64) NOT NULL,
    meeting_id character varying(64) NOT NULL,
    seq integer NOT NULL,
    title character varying(255) NOT NULL,
    description text,
    linked_type character varying(64),
    linked_ref character varying(255),
    presenter character varying(255),
    status character varying(64) NOT NULL,
    carried_from character varying(64),
    added_by character varying(255),
    added_at timestamp with time zone NOT NULL
);


--
-- Name: cf_attendance; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_attendance (
    tenant_id character varying(64) NOT NULL,
    meeting_id character varying(64) NOT NULL,
    attendee_ref character varying(255) NOT NULL,
    member_id character varying(64),
    attendance character varying(64) NOT NULL,
    voting smallint NOT NULL,
    proxy_for character varying(64),
    marked_by character varying(255),
    marked_at timestamp with time zone NOT NULL
);


--
-- Name: cf_case; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_case (
    tenant_id character varying(64) NOT NULL,
    case_id character varying(64) NOT NULL,
    case_type character varying(64) NOT NULL,
    type_version integer NOT NULL,
    case_number character varying(255) NOT NULL,
    title character varying(255) NOT NULL,
    status character varying(64) NOT NULL,
    stage character varying(64),
    jurisdiction character varying(255),
    org_unit character varying(64),
    owner_seat character varying(64),
    priority character varying(64),
    confidentiality character varying(64) NOT NULL,
    business_key character varying(255),
    cmmn_case_instance_id character varying(64),
    process_instance_id character varying(64),
    merged_into character varying(64),
    split_from character varying(64),
    attributes_json text,
    opened_by character varying(255) NOT NULL,
    opened_at timestamp with time zone NOT NULL,
    closed_at timestamp with time zone,
    closed_by character varying(255),
    close_reason text,
    row_version bigint NOT NULL
);


--
-- Name: cf_case_link; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_case_link (
    tenant_id character varying(64) NOT NULL,
    link_id character varying(64) NOT NULL,
    from_case character varying(64) NOT NULL,
    to_case character varying(64) NOT NULL,
    link_type character varying(64) NOT NULL,
    reason text,
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL,
    removed_at timestamp with time zone
);


--
-- Name: cf_case_party; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_case_party (
    tenant_id character varying(64) NOT NULL,
    case_party_id character varying(64) NOT NULL,
    case_id character varying(64) NOT NULL,
    party_id character varying(64) NOT NULL,
    party_role character varying(64) NOT NULL,
    capacity character varying(255),
    represented_by character varying(64),
    masked smallint NOT NULL,
    valid_from timestamp with time zone NOT NULL,
    valid_to timestamp with time zone,
    added_by character varying(255),
    added_at timestamp with time zone NOT NULL,
    removed_by character varying(255),
    remove_reason text
);


--
-- Name: cf_case_record; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_case_record (
    tenant_id character varying(64) NOT NULL,
    record_id character varying(64) NOT NULL,
    case_id character varying(64) NOT NULL,
    record_type character varying(64) NOT NULL,
    record_ref character varying(255) NOT NULL,
    relation character varying(64) NOT NULL,
    title character varying(255),
    added_by character varying(255),
    added_at timestamp with time zone NOT NULL,
    removed_at timestamp with time zone
);


--
-- Name: cf_committee; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_committee (
    tenant_id character varying(64) NOT NULL,
    committee_id character varying(64) NOT NULL,
    committee_kind character varying(64) NOT NULL,
    name character varying(255) NOT NULL,
    org_unit character varying(64),
    constitution_ref character varying(255),
    constituted_by character varying(255),
    constituted_at timestamp with time zone NOT NULL,
    valid_from timestamp with time zone NOT NULL,
    valid_to timestamp with time zone,
    quorum_rule character varying(64) NOT NULL,
    chair_required smallint NOT NULL,
    min_notice_hours integer NOT NULL,
    terms_json text,
    status character varying(64) NOT NULL,
    reconstituted_from character varying(64),
    row_version bigint NOT NULL
);


--
-- Name: cf_committee_member; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_committee_member (
    tenant_id character varying(64) NOT NULL,
    member_id character varying(64) NOT NULL,
    committee_id character varying(64) NOT NULL,
    person_ref character varying(255),
    seat_ref character varying(64),
    display_name character varying(255),
    member_role character varying(64) NOT NULL,
    voting smallint NOT NULL,
    valid_from timestamp with time zone NOT NULL,
    valid_to timestamp with time zone,
    added_by character varying(255)
);


--
-- Name: cf_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_config (
    tenant_id character varying(64) NOT NULL,
    config_kind character varying(64) NOT NULL,
    config_key character varying(64) NOT NULL,
    version integer NOT NULL,
    definition_json text NOT NULL,
    content_hash character varying(64) NOT NULL,
    active smallint NOT NULL,
    defined_by character varying(255),
    defined_at timestamp with time zone NOT NULL
);


--
-- Name: cf_deadline; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_deadline (
    tenant_id character varying(64) NOT NULL,
    deadline_id character varying(64) NOT NULL,
    scope_type character varying(64) NOT NULL,
    scope_id character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    owner_seat character varying(64),
    owner_person character varying(255),
    started_at timestamp with time zone NOT NULL,
    due_at timestamp with time zone NOT NULL,
    warn_at timestamp with time zone,
    state character varying(64) NOT NULL,
    escalation_level integer NOT NULL,
    ladder_json text,
    last_escalated_at timestamp with time zone,
    met_at timestamp with time zone,
    extension_count integer NOT NULL,
    calendar character varying(64),
    zone_id character varying(64),
    next_check_at timestamp with time zone,
    row_version bigint NOT NULL
);


--
-- Name: cf_decision; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_decision (
    tenant_id character varying(64) NOT NULL,
    decision_id character varying(64) NOT NULL,
    meeting_id character varying(64) NOT NULL,
    item_id character varying(64),
    decision_text text NOT NULL,
    outcome character varying(64) NOT NULL,
    votes_for integer NOT NULL,
    votes_against integer NOT NULL,
    abstentions integer NOT NULL,
    dissent_json text,
    recorded_by character varying(255),
    recorded_at timestamp with time zone NOT NULL
);


--
-- Name: cf_document; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_document (
    tenant_id character varying(64) NOT NULL,
    document_id character varying(64) NOT NULL,
    case_id character varying(64) NOT NULL,
    folder_id character varying(64),
    content_item_id character varying(64) NOT NULL,
    title character varying(255) NOT NULL,
    doc_type character varying(64),
    confidentiality character varying(64) NOT NULL,
    exhibit smallint NOT NULL,
    exhibit_ref character varying(255),
    added_by character varying(255),
    added_at timestamp with time zone NOT NULL,
    removed_at timestamp with time zone
);


--
-- Name: cf_event; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_event (
    tenant_id character varying(64) NOT NULL,
    event_id character varying(64) NOT NULL,
    scope_type character varying(64) NOT NULL,
    scope_id character varying(64) NOT NULL,
    event_type character varying(64) NOT NULL,
    occurred_at timestamp with time zone NOT NULL,
    actor character varying(255),
    summary character varying(255),
    payload_json text,
    source character varying(64) NOT NULL
);


--
-- Name: cf_folder; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_folder (
    tenant_id character varying(64) NOT NULL,
    folder_id character varying(64) NOT NULL,
    case_id character varying(64) NOT NULL,
    parent_folder_id character varying(64),
    name character varying(255) NOT NULL,
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: cf_hearing; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_hearing (
    tenant_id character varying(64) NOT NULL,
    hearing_id character varying(64) NOT NULL,
    case_id character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    forum character varying(255),
    scheduled_at timestamp with time zone NOT NULL,
    status character varying(64) NOT NULL,
    outcome character varying(64),
    outcome_text text,
    next_date timestamp with time zone,
    external_ref character varying(255),
    recorded_by character varying(255),
    recorded_at timestamp with time zone NOT NULL
);


--
-- Name: cf_meeting; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_meeting (
    tenant_id character varying(64) NOT NULL,
    meeting_id character varying(64) NOT NULL,
    committee_id character varying(64) NOT NULL,
    meeting_number character varying(255),
    title character varying(255) NOT NULL,
    scheduled_at timestamp with time zone NOT NULL,
    ends_at timestamp with time zone,
    venue character varying(255),
    venue_booking_ref character varying(255),
    meeting_mode character varying(64) NOT NULL,
    status character varying(64) NOT NULL,
    quorum_required integer NOT NULL,
    quorum_present integer,
    chair_member_id character varying(64),
    urgent_reason text,
    case_id character varying(64),
    adjourned_to character varying(64),
    started_at timestamp with time zone,
    ended_at timestamp with time zone,
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL,
    row_version bigint NOT NULL
);


--
-- Name: cf_minutes; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_minutes (
    tenant_id character varying(64) NOT NULL,
    meeting_id character varying(64) NOT NULL,
    version integer NOT NULL,
    body text NOT NULL,
    status character varying(64) NOT NULL,
    content_hash character varying(64) NOT NULL,
    drafted_by character varying(255) NOT NULL,
    drafted_at timestamp with time zone NOT NULL,
    comments_json text,
    approved_by character varying(255),
    approved_at timestamp with time zone,
    esign_ref character varying(255),
    circulated_at timestamp with time zone
);


--
-- Name: cf_note; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_note (
    tenant_id character varying(64) NOT NULL,
    note_id character varying(64) NOT NULL,
    case_id character varying(64) NOT NULL,
    body text NOT NULL,
    visibility character varying(64) NOT NULL,
    author character varying(255) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    supersedes character varying(64),
    superseded smallint NOT NULL
);


--
-- Name: cf_notice; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_notice (
    tenant_id character varying(64) NOT NULL,
    notice_id character varying(64) NOT NULL,
    meeting_id character varying(64) NOT NULL,
    notice_kind character varying(64) NOT NULL,
    recipient_ref character varying(255) NOT NULL,
    channel character varying(64),
    content_hash character varying(64) NOT NULL,
    delivery_ref character varying(255),
    sent_by character varying(255),
    sent_at timestamp with time zone NOT NULL,
    acknowledged_at timestamp with time zone
);


--
-- Name: cf_number_seq; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_number_seq (
    tenant_id character varying(64) NOT NULL,
    series_key character varying(255) NOT NULL,
    period_key character varying(64) NOT NULL,
    next_value bigint NOT NULL
);


--
-- Name: cf_party; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_party (
    tenant_id character varying(64) NOT NULL,
    party_id character varying(64) NOT NULL,
    party_kind character varying(64) NOT NULL,
    display_name character varying(255) NOT NULL,
    name_key character varying(255) NOT NULL,
    identifiers_json text,
    identifier_keys text,
    contact_json text,
    external_ref character varying(255),
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: cf_party_key; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_party_key (
    tenant_id character varying(64) NOT NULL,
    key_hash character varying(64) NOT NULL,
    party_id character varying(64) NOT NULL
);


--
-- Name: cf_reference; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_reference (
    tenant_id character varying(64) NOT NULL,
    reference_id character varying(64) NOT NULL,
    ref_kind character varying(64) NOT NULL,
    kind_version integer NOT NULL,
    ref_number character varying(255) NOT NULL,
    source_name character varying(255),
    source_category character varying(64),
    source_ref character varying(255),
    subject character varying(255) NOT NULL,
    subject_key character varying(64) NOT NULL,
    body text,
    received_at timestamp with time zone NOT NULL,
    received_via character varying(64),
    priority character varying(64),
    status character varying(64) NOT NULL,
    assigned_seat character varying(64),
    assigned_person character varying(255),
    org_unit character varying(64),
    due_at timestamp with time zone,
    deadline_id character varying(64),
    case_id character varying(64),
    parent_reference_id character varying(64),
    attributes_json text,
    reply_draft text,
    reply_drafted_by character varying(255),
    reply_text text,
    reply_ref character varying(255),
    replied_by character varying(255),
    replied_at timestamp with time zone,
    reply_approved_by character varying(255),
    late smallint NOT NULL,
    closed_at timestamp with time zone,
    close_reason text,
    created_by character varying(255),
    row_version bigint NOT NULL
);


--
-- Name: cf_reference_move; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cf_reference_move (
    tenant_id character varying(64) NOT NULL,
    move_id character varying(64) NOT NULL,
    reference_id character varying(64) NOT NULL,
    from_seat character varying(64),
    to_seat character varying(64),
    move_kind character varying(64) NOT NULL,
    remarks text,
    moved_by character varying(255),
    moved_at timestamp with time zone NOT NULL
);


--
-- Name: cfg_case_binding; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cfg_case_binding (
    tenant_id character varying(64) NOT NULL,
    root_id character varying(64) NOT NULL,
    binding text NOT NULL,
    bound_at timestamp with time zone NOT NULL
);


--
-- Name: cfg_change; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cfg_change (
    change_id bigint NOT NULL,
    profile_id character varying(255) NOT NULL,
    version character varying(64) NOT NULL,
    action character varying(64) NOT NULL,
    actor character varying(255),
    at_time timestamp with time zone NOT NULL,
    content_hash character varying(64),
    reason text
);


--
-- Name: cfg_change_change_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.cfg_change ALTER COLUMN change_id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.cfg_change_change_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: cfg_master_code; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cfg_master_code (
    scope_id character varying(64) NOT NULL,
    scheme_id character varying(64) NOT NULL,
    segment_id character varying(64) NOT NULL,
    parent_code character varying(64) NOT NULL,
    code character varying(64) NOT NULL,
    valid_from character varying(64) NOT NULL,
    valid_to character varying(64),
    name_json text,
    flags_json text,
    source_ref character varying(255)
);


--
-- Name: cfg_profile; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cfg_profile (
    profile_id character varying(255) NOT NULL,
    version character varying(64) NOT NULL,
    layer_id character varying(64) NOT NULL,
    status character varying(64) NOT NULL,
    effective_from character varying(64),
    effective_to character varying(64),
    content_hash character varying(64) NOT NULL,
    document_json text NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: cfg_series; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cfg_series (
    scope_id character varying(64) NOT NULL,
    series_id character varying(64) NOT NULL,
    unit_id character varying(64) NOT NULL,
    period character varying(64) NOT NULL,
    last_no bigint NOT NULL
);


--
-- Name: cfg_series_reservation; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cfg_series_reservation (
    scope_id character varying(64) NOT NULL,
    series_id character varying(64) NOT NULL,
    res_key character varying(255) NOT NULL,
    unit_id character varying(64),
    period character varying(64),
    number_no bigint NOT NULL,
    display character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: ch_conversation; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ch_conversation (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    title character varying(255),
    case_ref character varying(255),
    retention_class character varying(64) NOT NULL,
    created_by character varying(255) NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: ch_inbound_seen; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ch_inbound_seen (
    tenant_id character varying(64) NOT NULL,
    channel character varying(255) NOT NULL,
    message_id character varying(255) NOT NULL,
    seen_at timestamp with time zone NOT NULL,
    external_id character varying(255),
    principal_id character varying(255),
    media_ref text,
    media_state character varying(64),
    media_attempt integer,
    media_next_at timestamp with time zone,
    media_owner character varying(255),
    media_epoch bigint,
    media_doc text,
    media_error text
);


--
-- Name: ch_message; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ch_message (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    conversation_id character varying(64) NOT NULL,
    sender character varying(255) NOT NULL,
    body text,
    attachments text NOT NULL,
    client_key character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: ch_message_gram; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ch_message_gram (
    message_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    gram character varying(64) NOT NULL
);


--
-- Name: ch_opt_in; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ch_opt_in (
    tenant_id character varying(64) NOT NULL,
    channel character varying(64) NOT NULL,
    external_id character varying(255) NOT NULL,
    principal_id character varying(255) NOT NULL,
    state character varying(64) NOT NULL,
    evidence text,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: ch_participant; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ch_participant (
    conversation_id character varying(64) NOT NULL,
    principal_id character varying(255) NOT NULL,
    added_by character varying(255) NOT NULL,
    added_at timestamp with time zone NOT NULL
);


--
-- Name: ch_poll_cursor; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ch_poll_cursor (
    tenant_id character varying(64) NOT NULL,
    channel character varying(255) NOT NULL,
    cursor_val character varying(255) NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: cmp_audit_evidence; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_audit_evidence (
    tenant_id character varying(64) NOT NULL,
    audit_id character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    period_from timestamp with time zone,
    period_to timestamp with time zone,
    auditor character varying(255),
    accreditation_ref character varying(255),
    independent smallint NOT NULL,
    completed_at timestamp with time zone NOT NULL,
    findings_json text,
    report_hash character varying(64),
    next_due_at timestamp with time zone NOT NULL,
    authority_report_ref character varying(255),
    recorded_by character varying(255)
);


--
-- Name: cmp_breach; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_breach (
    tenant_id character varying(64) NOT NULL,
    breach_id character varying(64) NOT NULL,
    detected_at timestamp with time zone,
    aware_at timestamp with time zone NOT NULL,
    facts_json text,
    status character varying(64) NOT NULL,
    authority_notified_at timestamp with time zone,
    authority_ref character varying(255),
    report_due_at timestamp with time zone,
    extension_until timestamp with time zone,
    extension_ref character varying(255),
    reported_at timestamp with time zone,
    report_ref character varying(255),
    report_late smallint NOT NULL,
    subjects_affected bigint NOT NULL,
    subjects_notified bigint NOT NULL,
    incident_ids_json text,
    registered_by character varying(255),
    registered_at timestamp with time zone NOT NULL,
    closed_at timestamp with time zone,
    process_instance_id character varying(64),
    risk_outcome character varying(64),
    risk_json text,
    high_risk smallint DEFAULT 0 NOT NULL,
    delay_until timestamp with time zone,
    delay_ref character varying(255),
    plan_process_instance_id character varying(64)
);


--
-- Name: cmp_breach_notice; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_breach_notice (
    tenant_id character varying(64) NOT NULL,
    breach_id character varying(64) NOT NULL,
    principal_ref character varying(255) NOT NULL,
    delivery_ref character varying(255),
    sent_at timestamp with time zone
);


--
-- Name: cmp_breach_plan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_breach_plan (
    tenant_id character varying(64) NOT NULL,
    breach_id character varying(64) NOT NULL,
    rule_code character varying(64) NOT NULL,
    recipient character varying(64) NOT NULL,
    authority character varying(64),
    due_at timestamp with time zone,
    status character varying(64) NOT NULL,
    sent_at timestamp with time zone,
    ref character varying(255),
    late smallint NOT NULL,
    citation character varying(255)
);


--
-- Name: cmp_breach_root; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_breach_root (
    tenant_id character varying(64) NOT NULL,
    breach_id character varying(64) NOT NULL,
    root_id character varying(64) NOT NULL
);


--
-- Name: cmp_consent; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_consent (
    tenant_id character varying(64) NOT NULL,
    consent_id character varying(64) NOT NULL,
    principal_ref character varying(255) NOT NULL,
    notice_key character varying(64),
    notice_version integer,
    language character varying(64),
    status character varying(64) NOT NULL,
    channel character varying(255),
    given_at timestamp with time zone NOT NULL,
    withdrawn_at timestamp with time zone,
    consent_manager_id character varying(64),
    cm_artefact_id character varying(255),
    guardian_verification_id character varying(64),
    given_by character varying(255),
    legacy smallint NOT NULL,
    evidence_hash character varying(64)
);


--
-- Name: cmp_consent_purpose; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_consent_purpose (
    tenant_id character varying(64) NOT NULL,
    consent_id character varying(64) NOT NULL,
    purpose_code character varying(64) NOT NULL,
    principal_ref character varying(255) NOT NULL,
    status character varying(64) NOT NULL,
    given_at timestamp with time zone NOT NULL,
    withdrawn_at timestamp with time zone
);


--
-- Name: cmp_contact; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_contact (
    tenant_id character varying(64) NOT NULL,
    contact_id character varying(64) NOT NULL,
    role character varying(64) NOT NULL,
    name character varying(255) NOT NULL,
    designation character varying(255),
    organisation character varying(255),
    email character varying(255) NOT NULL,
    phone character varying(64),
    mobile character varying(64),
    address text,
    resident smallint NOT NULL,
    valid_from timestamp with time zone NOT NULL,
    valid_to timestamp with time zone,
    set_by character varying(255)
);


--
-- Name: cmp_disclosure; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_disclosure (
    tenant_id character varying(64) NOT NULL,
    disclosure_id character varying(64) NOT NULL,
    principal_ref character varying(255) NOT NULL,
    recipient character varying(255) NOT NULL,
    recipient_kind character varying(64) NOT NULL,
    purpose_code character varying(64),
    data_categories_json text,
    legal_ref character varying(255),
    withheld_from_access smallint NOT NULL,
    disclosed_at timestamp with time zone NOT NULL
);


--
-- Name: cmp_guardian_verification; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_guardian_verification (
    tenant_id character varying(64) NOT NULL,
    verification_id character varying(64) NOT NULL,
    principal_ref character varying(255) NOT NULL,
    guardian_ref character varying(255) NOT NULL,
    kind character varying(64) NOT NULL,
    method character varying(64) NOT NULL,
    issuer character varying(255),
    token_ref character varying(255),
    appointment character varying(64),
    order_ref character varying(255),
    status character varying(64) NOT NULL,
    verified_at timestamp with time zone NOT NULL,
    valid_until character varying(64),
    verified_by character varying(255),
    detail text
);


--
-- Name: cmp_impact_assessment; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_impact_assessment (
    tenant_id character varying(64) NOT NULL,
    assessment_id character varying(64) NOT NULL,
    activity_id character varying(64),
    scope text,
    risks_json text,
    measures_json text,
    residual_risk text,
    assessor character varying(255),
    independent smallint NOT NULL,
    assessed_at timestamp with time zone NOT NULL,
    next_due_at timestamp with time zone NOT NULL,
    authority_report_ref character varying(255),
    evidence_hash character varying(64)
);


--
-- Name: cmp_incident; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_incident (
    tenant_id character varying(64) NOT NULL,
    incident_id character varying(64) NOT NULL,
    authority character varying(64) NOT NULL,
    incident_type character varying(64) NOT NULL,
    occurred_at timestamp with time zone,
    noticed_at timestamp with time zone NOT NULL,
    due_at timestamp with time zone,
    warn_at timestamp with time zone,
    status character varying(64) NOT NULL,
    reported_at timestamp with time zone,
    late smallint NOT NULL,
    systems_json text,
    description text,
    indicators_json text,
    actions_taken text,
    breach_id character varying(64),
    report_refs_json text,
    follow_ups integer NOT NULL,
    registered_by character varying(255),
    registered_at timestamp with time zone NOT NULL,
    process_instance_id character varying(64),
    root_cause text,
    lessons_learned text,
    closed_at timestamp with time zone,
    closed_by character varying(255)
);


--
-- Name: cmp_lawful_request; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_lawful_request (
    tenant_id character varying(64) NOT NULL,
    request_id character varying(64) NOT NULL,
    authority character varying(255) NOT NULL,
    officer_name character varying(255),
    officer_designation character varying(255),
    legal_basis character varying(64) NOT NULL,
    reference character varying(255) NOT NULL,
    scope text,
    status character varying(64) NOT NULL,
    received_by character varying(255),
    received_at timestamp with time zone NOT NULL,
    due_at timestamp with time zone NOT NULL,
    late smallint NOT NULL,
    verified_by character varying(255),
    verified_at timestamp with time zone,
    rank_ok smallint,
    approved_by character varying(255),
    approved_at timestamp with time zone,
    responded_by character varying(255),
    responded_at timestamp with time zone,
    response_ref character varying(255),
    rejection_reason text
);


--
-- Name: cmp_log_segment; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_log_segment (
    tenant_id character varying(64) NOT NULL,
    segment_id character varying(64) NOT NULL,
    from_ts timestamp with time zone NOT NULL,
    to_ts timestamp with time zone NOT NULL,
    event_count bigint NOT NULL,
    sha256 character varying(64) NOT NULL,
    prev_sha256 character varying(64),
    storage_uri text NOT NULL,
    country character varying(64),
    sealed_at timestamp with time zone NOT NULL,
    purge_after timestamp with time zone NOT NULL,
    purged_at timestamp with time zone,
    sealed_by character varying(255)
);


--
-- Name: cmp_log_source; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_log_source (
    tenant_id character varying(64) NOT NULL,
    source_id character varying(64) NOT NULL,
    kind character varying(64),
    description text,
    country character varying(64),
    retention_days integer NOT NULL,
    forwarder character varying(255),
    updated_by character varying(255),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: cmp_national_id_vault; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_national_id_vault (
    tenant_id character varying(64) NOT NULL,
    reference_key character varying(64) NOT NULL,
    id_type character varying(64) NOT NULL,
    lookup_hash character varying(64) NOT NULL,
    number_enc text NOT NULL,
    masked character varying(64),
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: cmp_nomination; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_nomination (
    tenant_id character varying(64) NOT NULL,
    nomination_id character varying(64) NOT NULL,
    principal_ref character varying(255) NOT NULL,
    nominee_ref character varying(255) NOT NULL,
    nominee_name character varying(255),
    relationship character varying(64),
    contact_ref character varying(255),
    status character varying(64) NOT NULL,
    registered_at timestamp with time zone NOT NULL,
    revoked_at timestamp with time zone,
    invoked_at timestamp with time zone,
    invocation_event character varying(64),
    evidence_ref character varying(255),
    verified_by character varying(255)
);


--
-- Name: cmp_notice; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_notice (
    tenant_id character varying(64) NOT NULL,
    notice_key character varying(64) NOT NULL,
    version integer NOT NULL,
    language character varying(64) NOT NULL,
    purposes_json text,
    body_text text,
    body_html text,
    content_hash character varying(64) NOT NULL,
    published_by character varying(255),
    published_at timestamp with time zone NOT NULL
);


--
-- Name: cmp_notice_delivery; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_notice_delivery (
    tenant_id character varying(64) NOT NULL,
    delivery_id character varying(64) NOT NULL,
    principal_ref character varying(255) NOT NULL,
    notice_key character varying(64),
    version integer,
    language character varying(64),
    kind character varying(64) NOT NULL,
    channel character varying(255),
    delivery_ref character varying(255),
    delivered_at timestamp with time zone NOT NULL
);


--
-- Name: cmp_ntp_check; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_ntp_check (
    tenant_id character varying(64) NOT NULL,
    check_id character varying(64) NOT NULL,
    checked_at timestamp with time zone NOT NULL,
    ok smallint NOT NULL,
    jvm_offset_ms bigint,
    db_offset_ms bigint,
    best_server character varying(255),
    results_json text,
    detail character varying(255)
);


--
-- Name: cmp_objection; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_objection (
    tenant_id character varying(64) NOT NULL,
    principal_ref character varying(255) NOT NULL,
    purpose_code character varying(64) NOT NULL,
    channel character varying(255),
    objected_at timestamp with time zone NOT NULL
);


--
-- Name: cmp_otp_challenge; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_otp_challenge (
    tenant_id character varying(64) NOT NULL,
    challenge_id character varying(64) NOT NULL,
    identifier_type character varying(64) NOT NULL,
    identifier_hash character varying(64) NOT NULL,
    code_hash character varying(64) NOT NULL,
    salt character varying(64) NOT NULL,
    status character varying(64) NOT NULL,
    attempts integer NOT NULL,
    issued_at timestamp with time zone NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    locked_until timestamp with time zone,
    verified_at timestamp with time zone,
    consumed_at timestamp with time zone,
    client_hash character varying(64)
);


--
-- Name: cmp_processing_activity; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_processing_activity (
    tenant_id character varying(64) NOT NULL,
    activity_id character varying(64) NOT NULL,
    purpose_code character varying(64) NOT NULL,
    process_key character varying(255),
    description text,
    data_categories_json text,
    processors_json text,
    recipients_json text,
    storage_country character varying(64),
    transfers_json text,
    automated_decision smallint NOT NULL,
    algorithmic_software smallint NOT NULL,
    high_risk smallint NOT NULL,
    updated_by character varying(255),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: cmp_purpose; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_purpose (
    tenant_id character varying(64) NOT NULL,
    purpose_code character varying(64) NOT NULL,
    names_json text,
    descriptions_json text,
    data_items_json text,
    basis character varying(64) NOT NULL,
    legal_ref character varying(255),
    sub_ground character varying(64),
    register_ref character varying(255),
    standards_attested smallint NOT NULL,
    exemptions_json text,
    exemption_ref character varying(255),
    child_exemptions_json text,
    flags_json text,
    retention_trigger character varying(64),
    retention_seconds bigint,
    retention_class character varying(64),
    record_class character varying(64),
    record_retention_seconds bigint,
    record_retention_ref character varying(255),
    version integer NOT NULL,
    active smallint NOT NULL,
    defined_by character varying(255),
    defined_at timestamp with time zone NOT NULL,
    special_condition character varying(64)
);


--
-- Name: cmp_report; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_report (
    tenant_id character varying(64) NOT NULL,
    report_id character varying(64) NOT NULL,
    period_from timestamp with time zone NOT NULL,
    period_to timestamp with time zone NOT NULL,
    report_hash character varying(64) NOT NULL,
    generated_by character varying(255),
    generated_at timestamp with time zone NOT NULL
);


--
-- Name: cmp_restriction; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_restriction (
    tenant_id character varying(64) NOT NULL,
    restriction_id character varying(64) NOT NULL,
    principal_ref character varying(255) NOT NULL,
    recipient_pattern character varying(255) NOT NULL,
    purpose_code character varying(64),
    reason text,
    legal_ref character varying(255),
    active smallint NOT NULL,
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL,
    lifted_at timestamp with time zone
);


--
-- Name: cmp_retention_item; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_retention_item (
    tenant_id character varying(64) NOT NULL,
    item_id character varying(64) NOT NULL,
    root_id character varying(64) NOT NULL,
    principal_ref character varying(255),
    purpose_code character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    anchor_at timestamp with time zone,
    last_processed_at timestamp with time zone,
    last_approach_at timestamp with time zone,
    record_created_at timestamp with time zone,
    erase_due_at timestamp with time zone,
    notice_due_at timestamp with time zone,
    notice_sent_at timestamp with time zone,
    withdrawn smallint NOT NULL,
    attempts integer NOT NULL,
    last_error character varying(255),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: cmp_rights_request; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_rights_request (
    tenant_id character varying(64) NOT NULL,
    request_id character varying(64) NOT NULL,
    principal_ref character varying(255) NOT NULL,
    right_code character varying(64) NOT NULL,
    category character varying(64) NOT NULL,
    status character varying(64) NOT NULL,
    identifier_type character varying(64),
    channel character varying(255),
    acting_nominee_ref character varying(255),
    received_at timestamp with time zone NOT NULL,
    due_at timestamp with time zone NOT NULL,
    closed_at timestamp with time zone,
    process_instance_id character varying(64),
    details_json text,
    outcome text,
    outcome_hash character varying(64),
    response_text text,
    escalated smallint NOT NULL,
    late smallint NOT NULL,
    extended smallint DEFAULT 0 NOT NULL,
    extension_reason text,
    access_exception character varying(64)
);


--
-- Name: cmp_tier_status; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_tier_status (
    tenant_id character varying(64) NOT NULL,
    designated smallint NOT NULL,
    notification_ref character varying(255),
    notified_on timestamp with time zone,
    recorded_by character varying(255),
    recorded_at timestamp with time zone NOT NULL
);


--
-- Name: cmp_transfer_decision; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cmp_transfer_decision (
    tenant_id character varying(64) NOT NULL,
    decision_id character varying(64) NOT NULL,
    destination_country character varying(64),
    recipient character varying(255),
    purpose_code character varying(64),
    data_categories_json text,
    approval_ref character varying(255),
    allowed smallint NOT NULL,
    rule_id character varying(64) NOT NULL,
    reason text,
    decided_by character varying(255),
    decided_at timestamp with time zone NOT NULL
);


--
-- Name: connector_call; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.connector_call (
    operation_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    connector_id character varying(64) NOT NULL,
    operation character varying(64) NOT NULL,
    root_id character varying(64) NOT NULL,
    business_key character varying(255),
    request_json text,
    provider_ref character varying(255),
    last_result character varying(64) NOT NULL,
    last_error text,
    attempts integer NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: content_item; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.content_item (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    name character varying(255) NOT NULL,
    mime_type character varying(255),
    scope_type character varying(64),
    scope_id character varying(64),
    task_id character varying(64),
    current_version integer NOT NULL,
    deleted_flag smallint NOT NULL,
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: content_version; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.content_version (
    item_id character varying(64) NOT NULL,
    version integer NOT NULL,
    store_key character varying(255) NOT NULL,
    size_bytes bigint NOT NULL,
    sha256 character varying(64) NOT NULL,
    scan_state character varying(64) NOT NULL,
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: databasechangelog; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.databasechangelog (
    id character varying(255) NOT NULL,
    author character varying(255) NOT NULL,
    filename character varying(255) NOT NULL,
    dateexecuted timestamp without time zone NOT NULL,
    orderexecuted integer NOT NULL,
    exectype character varying(10) NOT NULL,
    md5sum character varying(35),
    description character varying(255),
    comments character varying(255),
    tag character varying(255),
    liquibase character varying(20),
    contexts character varying(255),
    labels character varying(255),
    deployment_id character varying(10)
);


--
-- Name: databasechangeloglock; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.databasechangeloglock (
    id integer NOT NULL,
    locked boolean NOT NULL,
    lockgranted timestamp without time zone,
    lockedby character varying(255)
);


--
-- Name: debug_breakpoint; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.debug_breakpoint (
    tenant_id character varying(64) NOT NULL,
    definition_key character varying(255) NOT NULL,
    activity_id character varying(255) NOT NULL,
    process_instance_id character varying(64)
);


--
-- Name: dlt_registration; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.dlt_registration (
    tenant_id character varying(64) NOT NULL,
    entity_id character varying(64),
    revision bigint NOT NULL,
    updated_by character varying(255),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: dlt_registration_item; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.dlt_registration_item (
    tenant_id character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    item_key character varying(255) NOT NULL,
    header character varying(64),
    body text,
    variable_count integer,
    registered_by character varying(255) NOT NULL,
    registered_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: dyn_injection; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.dyn_injection (
    id character varying(64) NOT NULL,
    tenant_id character varying(64),
    process_instance_id character varying(64) NOT NULL,
    source_definition_id character varying(64) NOT NULL,
    derived_definition_id character varying(64),
    kind character varying(64) NOT NULL,
    spec text NOT NULL,
    approved_by character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: env_binding; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.env_binding (
    tenant_id character varying(64) NOT NULL,
    env character varying(64) NOT NULL,
    name character varying(255) NOT NULL,
    version integer NOT NULL,
    value_ref character varying(1000) NOT NULL,
    state character varying(16) NOT NULL,
    created_by character varying(255) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    approved_by character varying(255),
    approved_at timestamp with time zone,
    reason character varying(1000)
);


--
-- Name: evt_channel_def; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.evt_channel_def (
    tenant_id character varying(64) NOT NULL,
    channel_key character varying(255) NOT NULL,
    version integer NOT NULL,
    definition text NOT NULL,
    sha256 character varying(64) NOT NULL,
    app_deployment_id character varying(64),
    created_at timestamp with time zone NOT NULL,
    state character varying(64) DEFAULT 'ACTIVE'::character varying NOT NULL,
    retired_by character varying(255),
    retired_at timestamp with time zone
);


--
-- Name: evt_definition_seq; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.evt_definition_seq (
    tenant_id character varying(64) NOT NULL,
    def_kind character varying(64) NOT NULL,
    def_key character varying(255) NOT NULL,
    last_version integer NOT NULL
);


--
-- Name: evt_event_def; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.evt_event_def (
    tenant_id character varying(64) NOT NULL,
    event_key character varying(255) NOT NULL,
    version integer NOT NULL,
    definition text NOT NULL,
    sha256 character varying(64) NOT NULL,
    app_deployment_id character varying(64),
    created_at timestamp with time zone NOT NULL,
    state character varying(64) DEFAULT 'ACTIVE'::character varying NOT NULL,
    retired_by character varying(255),
    retired_at timestamp with time zone
);


--
-- Name: evt_log; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.evt_log (
    id bigint NOT NULL,
    tenant_id character varying(64) NOT NULL,
    direction character varying(64) NOT NULL,
    channel_key character varying(255),
    event_key character varying(255),
    message_id character varying(255),
    correlation_key character varying(255),
    outcome character varying(64) NOT NULL,
    detail text,
    payload text,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: evt_log_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.evt_log ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.evt_log_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: exclusive_lease; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.exclusive_lease (
    tenant_id character varying(64) NOT NULL,
    scope_key character varying(255) NOT NULL,
    holder_task_id character varying(64) NOT NULL,
    lock_version bigint NOT NULL,
    expires_at_ms bigint NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: exec_job_slot; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.exec_job_slot (
    job_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    root_id character varying(64) NOT NULL,
    slot integer NOT NULL,
    owner_partition integer,
    owner_epoch bigint,
    recoveries integer DEFAULT 0 NOT NULL,
    created_at_ms bigint NOT NULL
);


--
-- Name: exec_map; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.exec_map (
    cluster_id character varying(64) NOT NULL,
    current_map_epoch bigint NOT NULL,
    target_map_epoch bigint,
    state character varying(64) NOT NULL,
    coordinator_node character varying(255),
    coordinator_epoch bigint DEFAULT 0 NOT NULL,
    coordinator_expires_at timestamp with time zone
);


--
-- Name: exec_node; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.exec_node (
    node_id character varying(255) NOT NULL,
    incarnation character varying(64) NOT NULL,
    started_at timestamp with time zone NOT NULL,
    heartbeat_at timestamp with time zone NOT NULL,
    draining smallint DEFAULT 0 NOT NULL
);


--
-- Name: exec_partition; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.exec_partition (
    partition_id integer NOT NULL,
    owner_node character varying(255),
    owner_incarnation character varying(64),
    owner_epoch bigint DEFAULT 0 NOT NULL,
    lease_expires_at timestamp with time zone,
    state character varying(64) NOT NULL,
    drain_deadline timestamp with time zone,
    map_epoch bigint NOT NULL
);


--
-- Name: exec_resize; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.exec_resize (
    resize_id character varying(64) NOT NULL,
    cluster_id character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    from_count integer NOT NULL,
    to_count integer NOT NULL,
    from_map_epoch bigint NOT NULL,
    to_map_epoch bigint NOT NULL,
    algorithm_version character varying(64) NOT NULL,
    moved_slot_count integer,
    moved_slots text,
    actor_id character varying(255) NOT NULL,
    reason text NOT NULL,
    requested_at timestamp with time zone NOT NULL,
    started_at timestamp with time zone,
    completed_at timestamp with time zone,
    failure text,
    handover_pause_ms bigint
);


--
-- Name: exec_slot; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.exec_slot (
    slot integer NOT NULL,
    partition_id integer NOT NULL,
    state character varying(64) NOT NULL,
    from_partition integer,
    move_started_at timestamp with time zone,
    map_epoch bigint NOT NULL
);


--
-- Name: fld_assignment; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_assignment (
    tenant_id character varying(64) NOT NULL,
    assignment_id character varying(64) NOT NULL,
    template_key character varying(64) NOT NULL,
    template_version integer NOT NULL,
    target_ref character varying(255) NOT NULL,
    target_label character varying(255),
    address text,
    lat_e7 bigint,
    lon_e7 bigint,
    fence_json text,
    assignee character varying(255),
    seat_id character varying(64),
    status character varying(64) NOT NULL,
    due_at timestamp with time zone,
    window_start timestamp with time zone,
    window_end timestamp with time zone,
    schedule_id character varying(64),
    selection_id character varying(64),
    task_id character varying(64),
    business_key character varying(255),
    submitted_packet_id character varying(64),
    submitted_device_id character varying(64),
    score_json text,
    attributes_json text,
    version integer NOT NULL,
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: fld_change; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_change (
    tenant_id character varying(64) NOT NULL,
    change_seq bigint NOT NULL,
    entity_kind character varying(64) NOT NULL,
    entity_id character varying(64) NOT NULL,
    principal_id character varying(255),
    op character varying(64) NOT NULL,
    changed_at timestamp with time zone NOT NULL
);


--
-- Name: fld_conflict; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_conflict (
    tenant_id character varying(64) NOT NULL,
    conflict_id character varying(64) NOT NULL,
    assignment_id character varying(64),
    operation_id character varying(64),
    device_id character varying(64),
    kind character varying(64) NOT NULL,
    client_json text,
    server_json text,
    status character varying(64) NOT NULL,
    resolution character varying(64),
    resolved_by character varying(255),
    resolved_at timestamp with time zone,
    note text,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: fld_device; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_device (
    tenant_id character varying(64) NOT NULL,
    device_id character varying(64) NOT NULL,
    principal_id character varying(255) NOT NULL,
    unit_id character varying(64),
    platform character varying(64),
    app_version character varying(64),
    public_key text,
    key_alg character varying(64),
    status character varying(64) NOT NULL,
    policy_json text,
    queue_key_id character varying(64),
    last_seq bigint NOT NULL,
    last_packet_hash character varying(64),
    registered_at timestamp with time zone NOT NULL,
    last_seen_at timestamp with time zone,
    status_reason character varying(255),
    status_changed_at timestamp with time zone
);


--
-- Name: fld_evidence; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_evidence (
    tenant_id character varying(64) NOT NULL,
    evidence_id character varying(64) NOT NULL,
    packet_id character varying(64),
    assignment_id character varying(64),
    item_id character varying(64),
    media_type character varying(64),
    sha256 character varying(64) NOT NULL,
    size_bytes bigint NOT NULL,
    storage_ref text NOT NULL,
    exif_json text,
    captured_at timestamp with time zone,
    lat_e7 bigint,
    lon_e7 bigint,
    accuracy_m bigint,
    integrity_status character varying(64) NOT NULL,
    integrity_json text,
    uploaded_by character varying(255),
    uploaded_at timestamp with time zone NOT NULL
);


--
-- Name: fld_finding; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_finding (
    tenant_id character varying(64) NOT NULL,
    finding_id character varying(64) NOT NULL,
    assignment_id character varying(64) NOT NULL,
    packet_id character varying(64),
    item_id character varying(64),
    severity character varying(64) NOT NULL,
    code character varying(64) NOT NULL,
    description text,
    status character varying(64) NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: fld_job; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_job (
    tenant_id character varying(64) NOT NULL,
    job_id character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    priority character varying(64) NOT NULL,
    lat_e7 bigint NOT NULL,
    lon_e7 bigint NOT NULL,
    address text,
    required_skills_json text,
    status character varying(64) NOT NULL,
    assigned_unit_id character varying(64),
    declined_json text,
    sla_target_seconds bigint NOT NULL,
    business_key character varying(255),
    created_at timestamp with time zone NOT NULL,
    offered_at timestamp with time zone,
    assigned_at timestamp with time zone,
    en_route_at timestamp with time zone,
    on_scene_at timestamp with time zone,
    completed_at timestamp with time zone,
    closed_at timestamp with time zone,
    outcome character varying(64),
    outcome_note text,
    proof_packet_id character varying(64),
    response_seconds bigint,
    sla_met smallint,
    attributes_json text,
    version integer NOT NULL,
    created_by character varying(255)
);


--
-- Name: fld_offer; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_offer (
    tenant_id character varying(64) NOT NULL,
    offer_id character varying(64) NOT NULL,
    job_id character varying(64) NOT NULL,
    unit_id character varying(64) NOT NULL,
    status character varying(64) NOT NULL,
    offered_at timestamp with time zone NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    responded_at timestamp with time zone,
    distance_m bigint,
    eta_seconds bigint,
    reason character varying(255)
);


--
-- Name: fld_packet; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_packet (
    tenant_id character varying(64) NOT NULL,
    packet_id character varying(64) NOT NULL,
    assignment_id character varying(64),
    device_id character varying(64) NOT NULL,
    operation_id character varying(64) NOT NULL,
    packet_type character varying(64) NOT NULL,
    device_seq bigint NOT NULL,
    packet_hash character varying(64) NOT NULL,
    prev_hash character varying(64),
    signature text,
    signature_ok smallint,
    device_time timestamp with time zone,
    received_at timestamp with time zone NOT NULL,
    lat_e7 bigint,
    lon_e7 bigint,
    accuracy_m bigint,
    mock_location smallint NOT NULL,
    integrity_status character varying(64) NOT NULL,
    integrity_json text,
    doc_json text NOT NULL
);


--
-- Name: fld_position; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_position (
    tenant_id character varying(64) NOT NULL,
    unit_id character varying(64) NOT NULL,
    fix_at timestamp with time zone NOT NULL,
    lat_e7 bigint NOT NULL,
    lon_e7 bigint NOT NULL,
    accuracy_m bigint,
    speed_cmps bigint,
    heading_deg integer,
    source character varying(64),
    trip_id character varying(64)
);


--
-- Name: fld_schedule; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_schedule (
    tenant_id character varying(64) NOT NULL,
    schedule_id character varying(64) NOT NULL,
    template_key character varying(64) NOT NULL,
    cadence_days integer NOT NULL,
    due_days integer NOT NULL,
    targets_json text NOT NULL,
    assignee_pool_json text,
    rotation_exclude_last integer NOT NULL,
    sample_size integer NOT NULL,
    risk_decision_key character varying(64),
    active smallint NOT NULL,
    next_run_at timestamp with time zone NOT NULL,
    last_run_at timestamp with time zone,
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: fld_selection; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_selection (
    tenant_id character varying(64) NOT NULL,
    selection_id character varying(64) NOT NULL,
    seed character varying(255) NOT NULL,
    method character varying(64) NOT NULL,
    population_hash character varying(64) NOT NULL,
    population_size integer NOT NULL,
    sample_size integer NOT NULL,
    weights_json text,
    selected_json text NOT NULL,
    drawn_by character varying(255),
    drawn_at timestamp with time zone NOT NULL
);


--
-- Name: fld_seq; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_seq (
    tenant_id character varying(64) NOT NULL,
    seq_name character varying(64) NOT NULL,
    next_value bigint NOT NULL
);


--
-- Name: fld_sync_op; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_sync_op (
    tenant_id character varying(64) NOT NULL,
    operation_id character varying(64) NOT NULL,
    device_id character varying(64) NOT NULL,
    packet_type character varying(64) NOT NULL,
    request_hash character varying(64) NOT NULL,
    status character varying(64) NOT NULL,
    result_json text,
    received_at timestamp with time zone NOT NULL
);


--
-- Name: fld_template; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_template (
    tenant_id character varying(64) NOT NULL,
    template_key character varying(64) NOT NULL,
    version integer NOT NULL,
    status character varying(64) NOT NULL,
    offline_capable smallint NOT NULL,
    doc_json text NOT NULL,
    content_hash character varying(64) NOT NULL,
    defined_by character varying(255),
    defined_at timestamp with time zone NOT NULL
);


--
-- Name: fld_trip; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_trip (
    tenant_id character varying(64) NOT NULL,
    trip_id character varying(64) NOT NULL,
    unit_id character varying(64) NOT NULL,
    job_id character varying(64),
    purpose character varying(255),
    status character varying(64) NOT NULL,
    started_at timestamp with time zone NOT NULL,
    ended_at timestamp with time zone,
    start_odometer bigint,
    end_odometer bigint,
    track_distance_m bigint,
    legs_json text,
    approved_by character varying(255),
    approved_at timestamp with time zone,
    rejection_reason text
);


--
-- Name: fld_unit; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fld_unit (
    tenant_id character varying(64) NOT NULL,
    unit_id character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    label character varying(255),
    skills_json text,
    home_lat_e7 bigint,
    home_lon_e7 bigint,
    status character varying(64) NOT NULL,
    last_lat_e7 bigint,
    last_lon_e7 bigint,
    last_accuracy_m bigint,
    last_fix_at timestamp with time zone,
    current_job_id character varying(64),
    org_unit_ref character varying(64),
    attributes_json text,
    version integer NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: form_def; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.form_def (
    tenant_id character varying(64) NOT NULL,
    form_key character varying(255) NOT NULL,
    version integer NOT NULL,
    definition text NOT NULL,
    sha256 character varying(64) NOT NULL,
    app_deployment_id character varying(64),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: form_draft; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.form_draft (
    tenant_id character varying(64) NOT NULL,
    draft_id character varying(64) NOT NULL,
    task_id character varying(64),
    start_package_hash bytea,
    form_key character varying(255) NOT NULL,
    form_version integer NOT NULL,
    owner_kind character varying(32) NOT NULL,
    owner_principal_id character varying(255),
    owner_seat_id character varying(64),
    revision bigint NOT NULL,
    data_ciphertext bytea,
    key_id character varying(64),
    updated_at timestamp with time zone NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    last_editor_principal_id character varying(255),
    form_version_hash character varying(64)
);


--
-- Name: form_submission; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.form_submission (
    submission_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    form_key character varying(255) NOT NULL,
    form_version integer NOT NULL,
    task_id character varying(64),
    root_id character varying(64),
    business_key character varying(255),
    action character varying(32) NOT NULL,
    submitted_by character varying(255) NOT NULL,
    seat_id character varying(64),
    acting_for_seat_id character varying(64),
    data_digest bytea NOT NULL,
    material_payload_hash bytea,
    data_ciphertext bytea,
    key_id character varying(64),
    submitted_at timestamp with time zone NOT NULL
);


--
-- Name: geo_external_layer; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.geo_external_layer (
    tenant_id character varying(64) NOT NULL,
    layer_ref character varying(64) NOT NULL,
    protocol character varying(64) NOT NULL,
    connector_id character varying(64) NOT NULL,
    base_url text NOT NULL,
    remote_name character varying(255) NOT NULL,
    service_version character varying(64),
    srs character varying(64),
    output_format character varying(255),
    import_layer character varying(64),
    attributes_json text,
    active smallint NOT NULL,
    updated_by character varying(255),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: geo_feature; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.geo_feature (
    tenant_id character varying(64) NOT NULL,
    feature_id character varying(255) NOT NULL,
    layer_code character varying(64) NOT NULL,
    level_code character varying(64) NOT NULL,
    code character varying(255) NOT NULL,
    parent_id character varying(255),
    names_json text,
    props_json text,
    geometry_json text NOT NULL,
    geom_type character varying(64) NOT NULL,
    min_lat_e7 bigint NOT NULL,
    min_lon_e7 bigint NOT NULL,
    max_lat_e7 bigint NOT NULL,
    max_lon_e7 bigint NOT NULL,
    centroid_lat_e7 bigint NOT NULL,
    centroid_lon_e7 bigint NOT NULL,
    geohash character varying(64) NOT NULL,
    area_m2 bigint NOT NULL,
    org_unit_ref character varying(255),
    version integer NOT NULL,
    active smallint NOT NULL,
    valid_from timestamp with time zone NOT NULL,
    valid_to timestamp with time zone,
    updated_by character varying(255),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: geo_feature_cell; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.geo_feature_cell (
    tenant_id character varying(64) NOT NULL,
    layer_code character varying(64) NOT NULL,
    cell character varying(64) NOT NULL,
    feature_id character varying(255) NOT NULL
);


--
-- Name: geo_fence; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.geo_fence (
    tenant_id character varying(64) NOT NULL,
    fence_id character varying(255) NOT NULL,
    kind character varying(64) NOT NULL,
    geometry_json text,
    center_lat_e7 bigint,
    center_lon_e7 bigint,
    radius_m bigint,
    feature_ref character varying(255),
    tolerance_m bigint NOT NULL,
    max_accuracy_m bigint NOT NULL,
    attributes_json text,
    active smallint NOT NULL,
    updated_by character varying(255),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: geo_layer; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.geo_layer (
    tenant_id character varying(64) NOT NULL,
    layer_code character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    names_json text,
    levels_json text NOT NULL,
    org_unit_linked smallint NOT NULL,
    index_precision integer NOT NULL,
    attributes_json text,
    version integer NOT NULL,
    updated_by character varying(255),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: geo_object_geometry; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.geo_object_geometry (
    tenant_id character varying(64) NOT NULL,
    object_type character varying(64) NOT NULL,
    object_id character varying(255) NOT NULL,
    attribute character varying(64) NOT NULL,
    geometry_json text NOT NULL,
    geom_type character varying(64) NOT NULL,
    min_lat_e7 bigint NOT NULL,
    min_lon_e7 bigint NOT NULL,
    max_lat_e7 bigint NOT NULL,
    max_lon_e7 bigint NOT NULL,
    centroid_lat_e7 bigint NOT NULL,
    centroid_lon_e7 bigint NOT NULL,
    geohash character varying(64) NOT NULL,
    tags_json text,
    updated_by character varying(255),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: grant_assignment; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.grant_assignment (
    tenant_id character varying(64) NOT NULL,
    assignment_id character varying(64) NOT NULL,
    role_key character varying(64) NOT NULL,
    subject_type character varying(32) NOT NULL,
    subject_id character varying(255) NOT NULL,
    valid_from timestamp with time zone NOT NULL,
    valid_to timestamp with time zone,
    state character varying(32) NOT NULL,
    requested_by character varying(255) NOT NULL,
    decided_by character varying(255),
    reason character varying(255),
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: grant_role; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.grant_role (
    tenant_id character varying(64) NOT NULL,
    role_key character varying(64) NOT NULL,
    name character varying(255) NOT NULL,
    permissions_json text NOT NULL,
    state character varying(32) NOT NULL,
    requested_by character varying(255) NOT NULL,
    decided_by character varying(255),
    row_version integer NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: hrm_activity_instance; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.hrm_activity_instance (
    id character varying(64) NOT NULL,
    tenant_id character varying(64),
    process_instance_id character varying(64),
    activity_id character varying(255),
    activity_type character varying(64),
    parent_id character varying(64),
    state character varying(64) NOT NULL,
    start_time timestamp with time zone,
    end_time timestamp with time zone,
    record_source character varying(16) DEFAULT 'ENGINE'::character varying NOT NULL,
    legacy_ref character varying(255),
    CONSTRAINT ck_hrm_activity_instance_recor CHECK (((record_source)::text = ANY ((ARRAY['ENGINE'::character varying, 'LEGACY'::character varying])::text[])))
);


--
-- Name: hrm_checkpoint; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.hrm_checkpoint (
    projector character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    root_id character varying(255) NOT NULL,
    last_seq bigint NOT NULL
);


--
-- Name: hrm_process_instance; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.hrm_process_instance (
    id character varying(64) NOT NULL,
    tenant_id character varying(64),
    scope_type character varying(64) NOT NULL,
    definition_key character varying(255),
    definition_id character varying(64),
    business_key character varying(255),
    state character varying(64),
    super_id character varying(64),
    root_id character varying(64),
    start_time timestamp with time zone,
    end_time timestamp with time zone,
    last_seq bigint NOT NULL,
    record_source character varying(16) DEFAULT 'ENGINE'::character varying NOT NULL,
    legacy_ref character varying(255),
    CONSTRAINT ck_hrm_process_instance_record CHECK (((record_source)::text = ANY ((ARRAY['ENGINE'::character varying, 'LEGACY'::character varying])::text[])))
);


--
-- Name: hrm_task; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.hrm_task (
    id character varying(64) NOT NULL,
    tenant_id character varying(64),
    process_instance_id character varying(64),
    case_instance_id character varying(64),
    task_def_key character varying(255),
    name character varying(255),
    assignee character varying(255),
    owner_id character varying(255),
    state character varying(64),
    delete_reason character varying(255),
    create_time timestamp with time zone,
    end_time timestamp with time zone,
    record_source character varying(16) DEFAULT 'ENGINE'::character varying NOT NULL,
    legacy_ref character varying(255),
    CONSTRAINT ck_hrm_task_record_source CHECK (((record_source)::text = ANY ((ARRAY['ENGINE'::character varying, 'LEGACY'::character varying])::text[])))
);


--
-- Name: idempotency_record; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.idempotency_record (
    tenant_id character varying(64) NOT NULL,
    command_type character varying(64) NOT NULL,
    idem_key character varying(255) NOT NULL,
    fp_version smallint NOT NULL,
    fingerprint bytea NOT NULL,
    principal_id character varying(255) NOT NULL,
    state character varying(64) NOT NULL,
    owner_node character varying(64),
    claim_epoch bigint NOT NULL,
    claim_expires_at timestamp with time zone NOT NULL,
    http_status smallint,
    response_body bytea,
    resource_ref character varying(255),
    created_at timestamp with time zone NOT NULL,
    completed_at timestamp with time zone,
    response_expires_at timestamp with time zone,
    key_expires_at timestamp with time zone,
    response_headers text
);


--
-- Name: inbox; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.inbox (
    tenant_id character varying(64) NOT NULL,
    source character varying(64) NOT NULL,
    message_id character varying(255) NOT NULL,
    received_at timestamp with time zone NOT NULL,
    state character varying(64) NOT NULL,
    correlation_key character varying(255),
    payload text,
    claim_owner character varying(64),
    claim_epoch bigint NOT NULL,
    claim_expires_at timestamp with time zone,
    next_attempt_at timestamp with time zone NOT NULL,
    expires_at timestamp with time zone NOT NULL
);


--
-- Name: instance_business_status; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.instance_business_status (
    instance_id character varying(64) NOT NULL,
    tenant_id character varying(64),
    business_status character varying(255) NOT NULL,
    updated_by character varying(255),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: instance_link; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.instance_link (
    id bigint NOT NULL,
    tenant_id character varying(64) NOT NULL,
    link_type character varying(64) NOT NULL,
    hierarchy_type character varying(64),
    source_type character varying(64) NOT NULL,
    source_id character varying(64) NOT NULL,
    target_type character varying(64) NOT NULL,
    target_id character varying(64) NOT NULL,
    root_type character varying(64),
    root_id character varying(64),
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: instance_link_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.instance_link ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.instance_link_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: integration_dead_letter; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.integration_dead_letter (
    id bigint NOT NULL,
    tenant_id character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    ref_id character varying(255) NOT NULL,
    destination character varying(255),
    root_id character varying(64),
    event_type character varying(255),
    payload text,
    error text,
    state character varying(64) NOT NULL,
    resolved_by character varying(255),
    resolution text,
    created_at timestamp with time zone NOT NULL,
    resolved_at timestamp with time zone
);


--
-- Name: integration_dead_letter_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.integration_dead_letter ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.integration_dead_letter_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: integration_dsc_certificate; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.integration_dsc_certificate (
    tenant_id character varying(64) NOT NULL,
    certificate_sha256 character varying(64) NOT NULL,
    enrolment_id character varying(64) NOT NULL,
    principal_id character varying(255) NOT NULL,
    issuer_dn character varying(1024) NOT NULL,
    serial_hex character varying(64) NOT NULL,
    subject_dn character varying(1024) NOT NULL,
    not_before timestamp with time zone NOT NULL,
    not_after timestamp with time zone NOT NULL,
    certificate bytea NOT NULL,
    status character varying(16) NOT NULL,
    enrolled_at timestamp with time zone NOT NULL,
    decided_by character varying(255),
    decided_at timestamp with time zone,
    decision_reason character varying(512),
    approval_seq bigint DEFAULT 0 NOT NULL
);


--
-- Name: integration_dsc_prepared; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.integration_dsc_prepared (
    tenant_id character varying(64) NOT NULL,
    prepare_id character varying(64) NOT NULL,
    task_id character varying(64) NOT NULL,
    document_id character varying(64) NOT NULL,
    document_version integer NOT NULL,
    document_sha256 character varying(64) NOT NULL,
    principal_id character varying(255) NOT NULL,
    signer_cert_sha256 character varying(64) NOT NULL,
    intended_signer_name character varying(255) NOT NULL,
    algorithm character varying(32) NOT NULL,
    prepared_digest_sha256 character varying(64) NOT NULL,
    signed_attributes bytea NOT NULL,
    signing_time timestamp with time zone NOT NULL,
    prepared_pdf bytea,
    created_at timestamp with time zone NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    used_at timestamp with time zone,
    outcome character varying(32),
    reason_code character varying(64),
    signed_document_version integer,
    completed_at timestamp with time zone,
    enrolment_id character varying(64) NOT NULL,
    enrolment_approval_seq bigint NOT NULL
);


--
-- Name: integration_leader; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.integration_leader (
    name character varying(64) NOT NULL,
    holder character varying(64),
    epoch bigint NOT NULL,
    expires_at timestamp with time zone NOT NULL
);


--
-- Name: integration_webhook_state; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.integration_webhook_state (
    destination character varying(255) NOT NULL,
    state character varying(64) NOT NULL,
    consecutive_failures integer NOT NULL,
    last_error text,
    disabled_at timestamp with time zone,
    changed_by character varying(255),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: job_acquire_lock; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.job_acquire_lock (
    lock_name character varying(64) NOT NULL,
    owner_id character varying(255),
    acquired_at timestamp with time zone
);


--
-- Name: job_trace_context; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.job_trace_context (
    job_id character varying(64) NOT NULL,
    kind character varying(16) NOT NULL,
    traceparent character varying(55) NOT NULL,
    tracestate character varying(512),
    created_at_ms bigint NOT NULL
);


--
-- Name: ldg_accounting; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ldg_accounting (
    entry_id bigint NOT NULL,
    tenant_id character varying(64) NOT NULL,
    reference character varying(255) NOT NULL,
    basis character varying(64) NOT NULL,
    debit character varying(255) NOT NULL,
    credit character varying(255) NOT NULL,
    amount bigint NOT NULL,
    currency character varying(64),
    functional_amount bigint,
    created_at timestamp with time zone NOT NULL,
    exported_at timestamp with time zone,
    payload_json text
);


--
-- Name: ldg_accounting_entry_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.ldg_accounting ALTER COLUMN entry_id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ldg_accounting_entry_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: ldg_balance; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ldg_balance (
    account_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    ledger_id character varying(64) NOT NULL,
    period character varying(64) NOT NULL,
    line_code character varying(255) NOT NULL,
    holder character varying(255) NOT NULL,
    stage character varying(64) NOT NULL,
    sub character varying(255) NOT NULL,
    currency character varying(64),
    total bigint NOT NULL,
    distributed_amt bigint NOT NULL,
    committed bigint NOT NULL,
    encumbered bigint NOT NULL,
    consumed bigint NOT NULL,
    state character varying(64) NOT NULL,
    version bigint NOT NULL,
    attrs_json text
);


--
-- Name: ldg_entry; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ldg_entry (
    tenant_id character varying(64) NOT NULL,
    reference character varying(255) NOT NULL,
    operation character varying(64) NOT NULL,
    audit_ref character varying(255),
    actor character varying(255),
    at_time timestamp with time zone NOT NULL,
    legs_json text NOT NULL,
    info_json text
);


--
-- Name: ldg_freeze; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ldg_freeze (
    tenant_id character varying(64) NOT NULL,
    order_id character varying(64) NOT NULL,
    predicate_json text NOT NULL,
    reason text,
    ordered_by character varying(255),
    ordered_at timestamp with time zone NOT NULL,
    released_at timestamp with time zone
);


--
-- Name: ldg_hold; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ldg_hold (
    tenant_id character varying(64) NOT NULL,
    reference character varying(255) NOT NULL,
    account_id character varying(64) NOT NULL,
    amount bigint NOT NULL,
    request_json text NOT NULL,
    held_at timestamp with time zone NOT NULL,
    released_at timestamp with time zone
);


--
-- Name: legal_hold; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.legal_hold (
    tenant_id character varying(64) NOT NULL,
    root_id character varying(64) NOT NULL,
    hold_id character varying(64) NOT NULL,
    reason text,
    held_by character varying(255) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    released_at timestamp with time zone,
    released_by character varying(255)
);


--
-- Name: mi_aggregate; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mi_aggregate (
    tenant_id character varying(64) NOT NULL,
    process_instance_id character varying(64) NOT NULL,
    mi_body_instance_id character varying(64) NOT NULL,
    loop_counter integer NOT NULL,
    payload text NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: mod_action; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mod_action (
    tenant_id character varying(64) NOT NULL,
    action_key character varying(255) NOT NULL,
    version integer NOT NULL,
    document text NOT NULL,
    active smallint NOT NULL,
    created_by character varying(255) NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: mod_action_run; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mod_action_run (
    operation_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    action_key character varying(255) NOT NULL,
    version integer NOT NULL,
    target_ref character varying(255) NOT NULL,
    actor character varying(255) NOT NULL,
    result_json text,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: mod_edit_lease; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mod_edit_lease (
    tenant_id character varying(64) NOT NULL,
    file_id character varying(255) NOT NULL,
    holder character varying(255) NOT NULL,
    fence bigint NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    requested_by character varying(255)
);


--
-- Name: mod_service_mock; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mod_service_mock (
    tenant_id character varying(64) NOT NULL,
    service character varying(255) NOT NULL,
    operation character varying(255) NOT NULL,
    when_input_json text,
    output_json text,
    error_code character varying(64),
    delay_ms bigint,
    enabled smallint NOT NULL,
    created_by character varying(255) NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: mod_takeover_draft; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mod_takeover_draft (
    id bigint NOT NULL,
    tenant_id character varying(64) NOT NULL,
    file_id character varying(255) NOT NULL,
    former character varying(255) NOT NULL,
    taken_by character varying(255) NOT NULL,
    content text,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: mod_takeover_draft_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.mod_takeover_draft ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.mod_takeover_draft_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: mod_template; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mod_template (
    tenant_id character varying(64) NOT NULL,
    template_id character varying(255) NOT NULL,
    version integer NOT NULL,
    kind character varying(64) NOT NULL,
    document text NOT NULL,
    created_by character varying(255) NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: mod_test_run; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.mod_test_run (
    run_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    package_id character varying(255) NOT NULL,
    report text NOT NULL,
    passed integer NOT NULL,
    failed integer NOT NULL,
    not_judged integer NOT NULL,
    created_by character varying(255) NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: notification_delivery; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.notification_delivery (
    tenant_id character varying(64) NOT NULL,
    operation_id character varying(64) NOT NULL,
    connector_id character varying(64) NOT NULL,
    root_id character varying(64) NOT NULL,
    message_id character varying(255),
    state character varying(64) NOT NULL,
    state_rank integer NOT NULL,
    reason character varying(255),
    reported_at character varying(64),
    source character varying(64) NOT NULL,
    reports integer NOT NULL,
    lookups integer NOT NULL,
    next_lookup_at timestamp with time zone,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: notification_delivery_report; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.notification_delivery_report (
    tenant_id character varying(64) NOT NULL,
    report_id character varying(255) NOT NULL,
    operation_id character varying(64) NOT NULL,
    received_at timestamp with time zone NOT NULL
);


--
-- Name: onb_run; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.onb_run (
    run_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    status character varying(64) NOT NULL,
    updated_ms bigint NOT NULL,
    document_json text NOT NULL
);


--
-- Name: operation_ledger; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.operation_ledger (
    operation_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    root_id character varying(64) NOT NULL,
    activity_instance_id character varying(255) NOT NULL,
    loop_counter integer NOT NULL,
    capability_class character varying(64) NOT NULL,
    request_fingerprint bytea,
    state character varying(64) NOT NULL,
    attempt_id character varying(64),
    lock_version bigint NOT NULL,
    attempts integer NOT NULL,
    outcome text,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    engine_work_id character varying(64),
    business_key character varying(255),
    topic character varying(255)
);


--
-- Name: ops_bulk_chunk; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_bulk_chunk (
    job_id character varying(64) NOT NULL,
    chunk_seq integer NOT NULL,
    row_count integer NOT NULL,
    invalid_count integer NOT NULL,
    byte_count bigint NOT NULL,
    chunk_hash character varying(64) NOT NULL,
    uploaded_by character varying(255),
    uploaded_at timestamp with time zone NOT NULL
);


--
-- Name: ops_bulk_job; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_bulk_job (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    object_type character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    expected_chunks integer,
    chunk_count integer NOT NULL,
    total_rows bigint NOT NULL,
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    closed_at timestamp with time zone,
    completed_at timestamp with time zone,
    creator_identity text
);


--
-- Name: ops_bulk_key; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_bulk_key (
    tenant_id character varying(64) NOT NULL,
    object_type character varying(64) NOT NULL,
    external_id character varying(255) NOT NULL,
    payload_hash character varying(64) NOT NULL,
    result_ref character varying(255),
    job_id character varying(64) NOT NULL,
    chunk_seq integer NOT NULL,
    row_seq integer NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: ops_bulk_row; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_bulk_row (
    job_id character varying(64) NOT NULL,
    chunk_seq integer NOT NULL,
    row_seq integer NOT NULL,
    external_id character varying(255),
    payload text NOT NULL,
    payload_hash character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    attempts integer NOT NULL,
    error_code character varying(64),
    error_text text,
    result_ref character varying(255),
    claimed_by character varying(64),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: ops_fmig_ack; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_fmig_ack (
    tenant_id character varying(64) NOT NULL,
    source_system character varying(64) NOT NULL,
    definition_id character varying(64) NOT NULL,
    definition_key character varying(255) NOT NULL,
    definition_version integer NOT NULL,
    listeners_sha256 character varying(64) NOT NULL,
    listeners_json text NOT NULL,
    reason text NOT NULL,
    acknowledged_by character varying(255) NOT NULL,
    acknowledged_at timestamp with time zone NOT NULL
);


--
-- Name: ops_fmig_item; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_fmig_item (
    run_id character varying(64) NOT NULL,
    source_instance_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    status character varying(64) NOT NULL,
    definition_key character varying(255),
    plan_json text NOT NULL,
    fingerprint character varying(64) NOT NULL,
    target_instance_id character varying(64),
    attempts integer DEFAULT 0 NOT NULL,
    error text,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: ops_fmig_run; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_fmig_run (
    run_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    source_system character varying(64) NOT NULL,
    source_tenant character varying(64),
    source_zone character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    mapping_json text NOT NULL,
    report_json text,
    planned bigint DEFAULT 0 NOT NULL,
    rejected bigint DEFAULT 0 NOT NULL,
    applied bigint DEFAULT 0 NOT NULL,
    failed bigint DEFAULT 0 NOT NULL,
    matched bigint DEFAULT 0 NOT NULL,
    mismatched bigint DEFAULT 0 NOT NULL,
    version bigint NOT NULL,
    created_by character varying(255) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: ops_index_job; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_index_job (
    generation bigint NOT NULL,
    tenant_id character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    indexed bigint NOT NULL,
    expected bigint NOT NULL,
    message text,
    updated_at timestamp with time zone NOT NULL,
    reason text
);


--
-- Name: ops_mig_checkpoint; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_mig_checkpoint (
    job_id character varying(64) NOT NULL,
    source_table character varying(64) NOT NULL,
    last_id character varying(255),
    copied bigint NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    failed bigint DEFAULT 0 NOT NULL,
    mismatched bigint DEFAULT 0 NOT NULL,
    status character varying(64) DEFAULT 'RUNNING'::character varying NOT NULL
);


--
-- Name: ops_mig_row; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_mig_row (
    job_id character varying(64) NOT NULL,
    source_table character varying(64) NOT NULL,
    source_id character varying(255) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    payload text NOT NULL,
    migrated_at timestamp with time zone NOT NULL
);


--
-- Name: ops_retention_run; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_retention_run (
    run_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    plan_id character varying(64) NOT NULL,
    plan_hash character varying(64) NOT NULL,
    reason text NOT NULL,
    purged integer NOT NULL,
    executed_by character varying(255) NOT NULL,
    executed_at timestamp with time zone NOT NULL
);


--
-- Name: ops_search_alias; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_search_alias (
    tenant_id character varying(64) NOT NULL,
    generation bigint NOT NULL,
    switched_at timestamp with time zone NOT NULL
);


--
-- Name: ops_search_doc; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_search_doc (
    generation bigint NOT NULL,
    tenant_id character varying(64) NOT NULL,
    doc_type character varying(64) NOT NULL,
    id character varying(255) NOT NULL,
    title character varying(255),
    body text
);


--
-- Name: ops_secret; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_secret (
    tenant_id character varying(64) NOT NULL,
    ref_name character varying(255) NOT NULL,
    envelope text NOT NULL,
    version integer NOT NULL,
    updated_by character varying(255) NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    reason text
);


--
-- Name: ops_usage_daily; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_usage_daily (
    tenant_id character varying(64) NOT NULL,
    day_utc character varying(64) NOT NULL,
    metric character varying(64) NOT NULL,
    value_num bigint NOT NULL
);


--
-- Name: ops_utc_cell; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_utc_cell (
    table_name character varying(64) NOT NULL,
    column_name character varying(64) NOT NULL,
    key_hash character varying(64) NOT NULL,
    key_json text NOT NULL,
    run_id character varying(64) NOT NULL,
    status character varying(32) NOT NULL,
    reason character varying(64),
    original_value timestamp with time zone,
    converted_value timestamp with time zone,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: ops_utc_gate; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_utc_gate (
    gate_id character varying(32) NOT NULL,
    state character varying(16) NOT NULL,
    run_id character varying(64),
    changed_by character varying(255) NOT NULL,
    changed_at timestamp with time zone NOT NULL,
    version bigint NOT NULL,
    CONSTRAINT ck_ops_utc_gate_state CHECK (((state)::text = ANY ((ARRAY['OPEN'::character varying, 'CLOSED'::character varying])::text[])))
);


--
-- Name: ops_utc_run; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_utc_run (
    run_id character varying(64) NOT NULL,
    tool_version character varying(64) NOT NULL,
    table_name character varying(64) NOT NULL,
    columns_json text NOT NULL,
    provenance_column character varying(64) NOT NULL,
    tenant_filter character varying(64),
    source_zone character varying(64) NOT NULL,
    cutover_at timestamp with time zone NOT NULL,
    fingerprint character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    rows_read bigint DEFAULT 0 NOT NULL,
    converted bigint DEFAULT 0 NOT NULL,
    already_utc bigint DEFAULT 0 NOT NULL,
    already_converted bigint DEFAULT 0 NOT NULL,
    unresolved bigint DEFAULT 0 NOT NULL,
    matched bigint DEFAULT 0 NOT NULL,
    mismatched bigint DEFAULT 0 NOT NULL,
    restored bigint DEFAULT 0 NOT NULL,
    last_key text,
    report_json text,
    maintenance_ref character varying(255),
    created_by character varying(255) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    version bigint NOT NULL,
    session_zone character varying(64)
);


--
-- Name: ops_variable; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ops_variable (
    scope_id character varying(64) NOT NULL,
    name character varying(255) NOT NULL,
    value_json text NOT NULL,
    updated_by character varying(255) NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    scope_type character varying(64) DEFAULT 'TENANT'::character varying NOT NULL,
    tenant_id character varying(64),
    version bigint DEFAULT 1 NOT NULL,
    reason text
);


--
-- Name: outbox; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.outbox (
    id bigint NOT NULL,
    tenant_id character varying(64) NOT NULL,
    root_id character varying(64) NOT NULL,
    root_seq bigint NOT NULL,
    event_type character varying(255) NOT NULL,
    event_id character varying(64) NOT NULL,
    payload text,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: outbox_delivery; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.outbox_delivery (
    outbox_id bigint NOT NULL,
    destination character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    root_id character varying(64) NOT NULL,
    root_seq bigint NOT NULL,
    ordered_flag smallint NOT NULL,
    state character varying(64) NOT NULL,
    attempts integer NOT NULL,
    next_attempt_at timestamp with time zone NOT NULL,
    claim_owner character varying(64),
    claim_epoch bigint NOT NULL,
    claim_expires_at timestamp with time zone,
    last_error text
);


--
-- Name: outbox_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.outbox ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.outbox_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: pack_batch_item; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pack_batch_item (
    tenant_id character varying(64) NOT NULL,
    batch_id character varying(255) NOT NULL,
    batch_round integer NOT NULL,
    item_key character varying(255) NOT NULL,
    outcome character varying(64),
    reason_code character varying(255),
    data_json text,
    opened_at timestamp with time zone NOT NULL,
    recorded_at timestamp with time zone
);


--
-- Name: pack_definition; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pack_definition (
    pack_key character varying(64) NOT NULL,
    version character varying(32) NOT NULL,
    name character varying(255) NOT NULL,
    package_hash bytea NOT NULL,
    manifest_json text NOT NULL,
    status character varying(32) NOT NULL,
    installed_at timestamp with time zone NOT NULL
);


--
-- Name: pack_ledger_account; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pack_ledger_account (
    tenant_id character varying(64) NOT NULL,
    ledger character varying(64) NOT NULL,
    account character varying(255) NOT NULL,
    unit character varying(32) NOT NULL,
    balance bigint NOT NULL,
    version bigint NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: pack_ledger_posting; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pack_ledger_posting (
    tenant_id character varying(64) NOT NULL,
    ledger character varying(64) NOT NULL,
    account character varying(255) NOT NULL,
    reference character varying(255) NOT NULL,
    delta bigint NOT NULL,
    state character varying(64) NOT NULL,
    balance_after bigint NOT NULL,
    created_at timestamp with time zone NOT NULL,
    reversed_at timestamp with time zone
);


--
-- Name: pack_operation; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pack_operation (
    operation_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    connector character varying(255) NOT NULL,
    operation character varying(255) NOT NULL,
    ledger_operation_id character varying(64),
    root_id character varying(64) NOT NULL,
    process_instance_id character varying(64),
    business_key character varying(255),
    payload_hash character varying(255),
    payload_json text,
    status character varying(64) NOT NULL,
    reason_code character varying(255),
    external_ref character varying(255),
    result_json text,
    cancel_requested smallint NOT NULL,
    generation integer NOT NULL,
    dispatched smallint NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: pack_tenant_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pack_tenant_config (
    tenant_id character varying(64) NOT NULL,
    pack_key character varying(64) NOT NULL,
    config_key character varying(255) NOT NULL,
    config_value text,
    version bigint NOT NULL,
    updated_by character varying(255) NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: package_signature; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.package_signature (
    tenant_id character varying(64) NOT NULL,
    package_hash bytea NOT NULL,
    signer_role character varying(16) NOT NULL,
    principal_id character varying(255),
    seat_id character varying(64),
    alg character varying(16) NOT NULL,
    key_id character varying(64) NOT NULL,
    signature bytea NOT NULL,
    signed_at timestamp with time zone NOT NULL
);


--
-- Name: package_version; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.package_version (
    tenant_id character varying(64) NOT NULL,
    package_key character varying(255) NOT NULL,
    version integer NOT NULL,
    package_hash bytea,
    state character varying(64) NOT NULL,
    manifest_json text NOT NULL,
    signature bytea,
    author character varying(255) NOT NULL,
    reviewer character varying(255),
    deployer character varying(255),
    engine_deployment_id character varying(64),
    retention_class character varying(32),
    created_at timestamp with time zone NOT NULL,
    state_changed_at timestamp with time zone NOT NULL,
    package_id character varying(64)
);


--
-- Name: pg_achievement; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pg_achievement (
    tenant_id character varying(64) NOT NULL,
    programme_id character varying(64) NOT NULL,
    indicator_key character varying(64) NOT NULL,
    period_id character varying(64) NOT NULL,
    org_unit character varying(64) NOT NULL,
    period_value numeric(24,6),
    cumulative_value numeric(24,6),
    weight_value numeric(24,6),
    source character varying(64) NOT NULL,
    source_ref character varying(64),
    contributors integer NOT NULL,
    computed_at timestamp with time zone NOT NULL
);


--
-- Name: pg_alert; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pg_alert (
    tenant_id character varying(64) NOT NULL,
    alert_id character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    programme_id character varying(64),
    indicator_key character varying(64),
    period_id character varying(64),
    org_unit character varying(64),
    subject_ref character varying(64),
    severity character varying(64) NOT NULL,
    message character varying(255) NOT NULL,
    measure numeric(24,6),
    threshold numeric(24,6),
    state character varying(64) NOT NULL,
    dedup_key character varying(255) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    acknowledged_by character varying(255),
    acknowledged_at timestamp with time zone
);


--
-- Name: pg_dashboard_snapshot; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pg_dashboard_snapshot (
    tenant_id character varying(64) NOT NULL,
    programme_id character varying(64) NOT NULL,
    period_id character varying(64) NOT NULL,
    org_unit character varying(64) NOT NULL,
    physical_pct numeric(24,6),
    financial_pct numeric(24,6),
    gap_pct numeric(24,6),
    returns_due integer,
    returns_accepted integer,
    returns_overdue integer,
    open_alerts integer,
    payload_json text,
    content_hash character varying(64) NOT NULL,
    computed_at timestamp with time zone NOT NULL
);


--
-- Name: pg_financial; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pg_financial (
    tenant_id character varying(64) NOT NULL,
    programme_id character varying(64) NOT NULL,
    period_id character varying(64) NOT NULL,
    org_unit character varying(64) NOT NULL,
    head character varying(64) NOT NULL,
    allocated bigint,
    released bigint,
    committed_amt bigint,
    expended bigint,
    currency character varying(64),
    source character varying(64) NOT NULL,
    updated_by character varying(255),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: pg_indicator; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pg_indicator (
    tenant_id character varying(64) NOT NULL,
    indicator_key character varying(64) NOT NULL,
    version integer NOT NULL,
    name character varying(255) NOT NULL,
    unit character varying(64) NOT NULL,
    frequency character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    aggregation character varying(64) NOT NULL,
    formula text,
    weight_indicator character varying(64),
    direction character varying(64) NOT NULL,
    cumulative smallint NOT NULL,
    decimals integer NOT NULL,
    validation_json text,
    parent_indicator_key character varying(64),
    weight numeric(24,6),
    active smallint NOT NULL,
    content_hash character varying(64) NOT NULL,
    defined_by character varying(255),
    defined_at timestamp with time zone NOT NULL
);


--
-- Name: pg_milestone; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pg_milestone (
    tenant_id character varying(64) NOT NULL,
    milestone_id character varying(64) NOT NULL,
    programme_id character varying(64) NOT NULL,
    org_unit character varying(64),
    name character varying(255) NOT NULL,
    seq integer NOT NULL,
    planned_start date,
    planned_end date NOT NULL,
    actual_start date,
    actual_end date,
    weight numeric(24,6) NOT NULL,
    percent_complete numeric(24,6) NOT NULL,
    status character varying(64) NOT NULL,
    depends_on_json text,
    evidence_json text,
    delay_days integer,
    row_version integer NOT NULL,
    updated_by character varying(255),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: pg_period; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pg_period (
    tenant_id character varying(64) NOT NULL,
    period_id character varying(64) NOT NULL,
    frequency character varying(64) NOT NULL,
    starts_on date NOT NULL,
    ends_on date NOT NULL,
    label character varying(64) NOT NULL,
    fiscal_year character varying(64) NOT NULL,
    seq_in_year integer NOT NULL,
    due_on date,
    state character varying(64) NOT NULL,
    state_reason character varying(255),
    changed_by character varying(255),
    changed_at timestamp with time zone
);


--
-- Name: pg_programme; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pg_programme (
    tenant_id character varying(64) NOT NULL,
    programme_id character varying(64) NOT NULL,
    parent_id character varying(64),
    kind character varying(64) NOT NULL,
    code character varying(64) NOT NULL,
    name character varying(255) NOT NULL,
    owner_org character varying(64),
    starts_on date,
    ends_on date,
    status character varying(64) NOT NULL,
    budget bigint,
    currency character varying(64),
    indicators_json text,
    attributes_json text,
    row_version integer NOT NULL,
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: pg_programme_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pg_programme_config (
    tenant_id character varying(64) NOT NULL,
    version integer NOT NULL,
    config_json text NOT NULL,
    content_hash character varying(64) NOT NULL,
    current_flag smallint NOT NULL,
    defined_by character varying(255),
    defined_at timestamp with time zone NOT NULL
);


--
-- Name: pg_return; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pg_return (
    tenant_id character varying(64) NOT NULL,
    return_id character varying(64) NOT NULL,
    return_key character varying(64) NOT NULL,
    return_version integer NOT NULL,
    period_id character varying(64) NOT NULL,
    org_unit character varying(64) NOT NULL,
    programme_id character varying(64),
    state character varying(64) NOT NULL,
    approval_level integer NOT NULL,
    due_on date,
    reminders_sent integer NOT NULL,
    last_reminder_at timestamp with time zone,
    submitted_by character varying(255),
    submitted_at timestamp with time zone,
    validated_at timestamp with time zone,
    accepted_by character varying(255),
    accepted_at timestamp with time zone,
    returned_by character varying(255),
    returned_reason character varying(255),
    frozen_at timestamp with time zone,
    reopened_reason character varying(255),
    late smallint NOT NULL,
    process_instance_id character varying(64),
    content_hash character varying(64),
    row_version integer NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: pg_return_def; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pg_return_def (
    tenant_id character varying(64) NOT NULL,
    return_key character varying(64) NOT NULL,
    version integer NOT NULL,
    name character varying(255) NOT NULL,
    frequency character varying(64) NOT NULL,
    programme_id character varying(64),
    indicators_json text NOT NULL,
    rules_json text,
    form_key character varying(64),
    form_version integer,
    validation_dmn_key character varying(64),
    due_offset_days integer NOT NULL,
    reminders_json text,
    approval_levels integer NOT NULL,
    reporting_level character varying(64),
    process_key character varying(64),
    active smallint NOT NULL,
    content_hash character varying(64) NOT NULL,
    defined_by character varying(255),
    defined_at timestamp with time zone NOT NULL
);


--
-- Name: pg_return_event; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pg_return_event (
    tenant_id character varying(64) NOT NULL,
    return_id character varying(64) NOT NULL,
    seq integer NOT NULL,
    from_state character varying(64),
    to_state character varying(64) NOT NULL,
    approval_level integer NOT NULL,
    actor character varying(255),
    reason character varying(255),
    at_time timestamp with time zone NOT NULL
);


--
-- Name: pg_return_finding; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pg_return_finding (
    tenant_id character varying(64) NOT NULL,
    return_id character varying(64) NOT NULL,
    seq integer NOT NULL,
    indicator_key character varying(64),
    severity character varying(64) NOT NULL,
    rule_code character varying(64) NOT NULL,
    message character varying(255) NOT NULL,
    acknowledged_by character varying(255),
    acknowledged_at timestamp with time zone,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: pg_return_value; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pg_return_value (
    tenant_id character varying(64) NOT NULL,
    return_id character varying(64) NOT NULL,
    indicator_key character varying(64) NOT NULL,
    num_value numeric(24,6),
    text_value text,
    remark character varying(255),
    updated_by character varying(255),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: pg_target; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pg_target (
    tenant_id character varying(64) NOT NULL,
    target_id character varying(64) NOT NULL,
    programme_id character varying(64) NOT NULL,
    indicator_key character varying(64) NOT NULL,
    period_id character varying(64) NOT NULL,
    org_unit character varying(64) NOT NULL,
    target_value numeric(24,6) NOT NULL,
    parent_target_id character varying(64),
    state character varying(64) NOT NULL,
    version integer NOT NULL,
    proposed_by character varying(255),
    proposed_at timestamp with time zone,
    approved_by character varying(255),
    approved_at timestamp with time zone,
    reason character varying(255),
    row_version integer NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: pipeline_run; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pipeline_run (
    run_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    pipeline_id character varying(64) NOT NULL,
    version character varying(64),
    definition_json text NOT NULL,
    params_json text,
    state character varying(64) NOT NULL,
    trigger_kind character varying(64),
    owner_node character varying(64),
    epoch bigint NOT NULL,
    heartbeat_expires_at timestamp with time zone,
    records_in bigint NOT NULL,
    records_out bigint NOT NULL,
    rejected bigint NOT NULL,
    error text,
    created_at timestamp with time zone NOT NULL,
    started_at timestamp with time zone,
    ended_at timestamp with time zone
);


--
-- Name: pipeline_schedule; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pipeline_schedule (
    tenant_id character varying(64) NOT NULL,
    pipeline_id character varying(64) NOT NULL,
    cron character varying(64) NOT NULL,
    zone_id character varying(64) NOT NULL,
    params_json text,
    next_run_at timestamp with time zone NOT NULL,
    enabled smallint NOT NULL
);


--
-- Name: pipeline_step_run; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pipeline_step_run (
    run_id character varying(64) NOT NULL,
    step_id character varying(64) NOT NULL,
    step_index integer NOT NULL,
    state character varying(64) NOT NULL,
    records_in bigint NOT NULL,
    records_out bigint NOT NULL,
    rejected bigint NOT NULL,
    output_ref character varying(255),
    checkpoint_no bigint NOT NULL,
    error text,
    started_at timestamp with time zone,
    ended_at timestamp with time zone
);


--
-- Name: port_batch; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.port_batch (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    batch_type character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    total_items integer NOT NULL,
    done_items integer NOT NULL,
    failed_items integer NOT NULL,
    config text,
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    reason character varying(255),
    four_eyes_flag smallint DEFAULT 0 NOT NULL,
    approved_by character varying(255),
    approved_at timestamp with time zone,
    completed_at timestamp with time zone
);


--
-- Name: port_batch_item; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.port_batch_item (
    batch_id character varying(64) NOT NULL,
    item_seq integer NOT NULL,
    item_ref character varying(255) NOT NULL,
    state character varying(64) NOT NULL,
    attempts integer NOT NULL,
    result text,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: port_case_ext_task; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.port_case_ext_task (
    id_ character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    case_inst_id character varying(64) NOT NULL,
    case_exec_id character varying(64) NOT NULL,
    case_def_id character varying(64) NOT NULL,
    activity_id character varying(255) NOT NULL,
    topic character varying(255) NOT NULL,
    worker_id character varying(255),
    lock_exp_time timestamp with time zone,
    retries integer,
    error_msg character varying(255),
    priority integer NOT NULL,
    created_at timestamp with time zone NOT NULL,
    version_ bigint NOT NULL
);


--
-- Name: port_case_file_item; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.port_case_file_item (
    tenant_id character varying(64) NOT NULL,
    case_inst_id character varying(64) NOT NULL,
    item_id character varying(255) NOT NULL,
    variable_name character varying(255) NOT NULL,
    definition_type character varying(255),
    state character varying(64) NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    version_ bigint NOT NULL
);


--
-- Name: port_case_migration; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.port_case_migration (
    id_ character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    case_inst_id character varying(64) NOT NULL,
    source_def_id character varying(64) NOT NULL,
    target_def_id character varying(64) NOT NULL,
    migrated_by character varying(255) NOT NULL,
    reason character varying(255) NOT NULL,
    executions integer NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: process_continuation; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.process_continuation (
    tenant_id character varying(64) NOT NULL,
    request_id character varying(255) NOT NULL,
    predecessor_id character varying(64) NOT NULL,
    successor_id character varying(64) NOT NULL,
    chain_root_id character varying(64) NOT NULL,
    generation integer NOT NULL,
    definition_id character varying(255) NOT NULL,
    business_key character varying(255),
    actor_id character varying(255) NOT NULL,
    reason text NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: process_trace; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.process_trace (
    process_instance_id character varying(64) NOT NULL,
    tenant_id character varying(64),
    root_process_instance_id character varying(64),
    trace_id character(32) NOT NULL,
    created_at_ms bigint NOT NULL
);


--
-- Name: reconciliation_attempt; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reconciliation_attempt (
    item_id bigint NOT NULL,
    attempts integer NOT NULL,
    not_found_streak integer NOT NULL,
    next_attempt_at timestamp with time zone NOT NULL,
    last_result text,
    escalated_task_id character varying(64),
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: reconciliation_item; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reconciliation_item (
    id bigint NOT NULL,
    tenant_id character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    operation_id character varying(64),
    root_id character varying(64),
    task_id character varying(64),
    state character varying(64) NOT NULL,
    details text,
    action character varying(64),
    resolved_by character varying(255),
    resolution text,
    created_at timestamp with time zone NOT NULL,
    resolved_at timestamp with time zone,
    engine_work_id character varying(64)
);


--
-- Name: reconciliation_item_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.reconciliation_item ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.reconciliation_item_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: reg_asset; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_asset (
    object_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    class_key character varying(64) NOT NULL,
    asset_tag character varying(255) NOT NULL,
    parent_asset_id character varying(64),
    location_ref character varying(255),
    geometry_ref character varying(255),
    custodian_ref character varying(255),
    acquisition_date character varying(64),
    in_service_date character varying(64),
    acquisition_value bigint,
    residual_value bigint,
    currency character varying(64),
    useful_life_months integer,
    depreciation_method character varying(64),
    depreciation_rate numeric(12,6),
    warranty_ref character varying(255),
    warranty_until character varying(64),
    disposed_date character varying(64),
    status character varying(64) NOT NULL,
    version bigint NOT NULL
);


--
-- Name: reg_asset_class; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_asset_class (
    tenant_id character varying(64) NOT NULL,
    class_key character varying(64) NOT NULL,
    parent_class character varying(64),
    version integer NOT NULL,
    definition_json text NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    updated_by character varying(255) NOT NULL
);


--
-- Name: reg_asset_movement; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_asset_movement (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    asset_id character varying(64) NOT NULL,
    from_location character varying(255),
    to_location character varying(255),
    from_custodian character varying(255),
    to_custodian character varying(255),
    reason character varying(255),
    moved_at timestamp with time zone NOT NULL,
    moved_by character varying(255) NOT NULL
);


--
-- Name: reg_certified_extract; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_certified_extract (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    book_id character varying(64) NOT NULL,
    from_entry bigint NOT NULL,
    to_entry bigint NOT NULL,
    purpose character varying(255),
    payload_json text NOT NULL,
    digest bytea NOT NULL,
    sig_alg character varying(64) NOT NULL,
    key_id character varying(255) NOT NULL,
    signature bytea NOT NULL,
    document_ref character varying(255),
    issued_at timestamp with time zone NOT NULL,
    issued_by character varying(255) NOT NULL
);


--
-- Name: reg_custody_event; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_custody_event (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    item_id character varying(64) NOT NULL,
    seq bigint NOT NULL,
    event_type character varying(64) NOT NULL,
    from_custodian character varying(255),
    to_custodian character varying(255),
    location_ref character varying(255),
    condition_text character varying(255),
    seal_no character varying(255),
    seal_intact smallint,
    from_signature_ref character varying(255),
    to_signature_ref character varying(255),
    witness_ref character varying(255),
    receipt_number character varying(255),
    transfer_id character varying(64),
    details_json text,
    occurred_at timestamp with time zone NOT NULL,
    recorded_by character varying(255) NOT NULL,
    prev_hash bytea NOT NULL,
    event_hash bytea NOT NULL,
    audit_event_id character varying(64) NOT NULL
);


--
-- Name: reg_custody_item; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_custody_item (
    object_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    label character varying(255) NOT NULL,
    label_kind character varying(64) NOT NULL,
    description character varying(255),
    case_ref character varying(255),
    container_id character varying(64),
    container_flag smallint NOT NULL,
    seal_no character varying(255),
    seal_status character varying(64) NOT NULL,
    custodian_ref character varying(255),
    location_ref character varying(255),
    custody_state character varying(64) NOT NULL,
    pending_transfer_id character varying(64),
    event_count bigint NOT NULL,
    head_hash bytea,
    last_event_at timestamp with time zone NOT NULL,
    version bigint NOT NULL
);


--
-- Name: reg_custody_transfer; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_custody_transfer (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    item_id character varying(64) NOT NULL,
    from_custodian character varying(255),
    to_custodian character varying(255) NOT NULL,
    to_location character varying(255),
    reason character varying(255),
    status character varying(64) NOT NULL,
    initiated_at timestamp with time zone NOT NULL,
    initiated_by character varying(255) NOT NULL,
    from_signature_ref character varying(255),
    resolved_at timestamp with time zone,
    resolved_by character varying(255),
    to_signature_ref character varying(255),
    condition_text character varying(255),
    seal_intact smallint,
    receipt_number character varying(255)
);


--
-- Name: reg_disposal_order; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_disposal_order (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    item_id character varying(64) NOT NULL,
    method character varying(64) NOT NULL,
    authority_ref character varying(255) NOT NULL,
    status character varying(64) NOT NULL,
    ordered_at timestamp with time zone NOT NULL,
    ordered_by character varying(255) NOT NULL,
    executed_at timestamp with time zone,
    executed_by character varying(255),
    details_json text
);


--
-- Name: reg_endorsement; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_endorsement (
    object_id character varying(64) NOT NULL,
    seq integer NOT NULL,
    tenant_id character varying(64) NOT NULL,
    endorsement_type character varying(64) NOT NULL,
    content_json text NOT NULL,
    made_at timestamp with time zone NOT NULL,
    made_by character varying(255) NOT NULL
);


--
-- Name: reg_instrument_doc; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_instrument_doc (
    object_id character varying(64) NOT NULL,
    doc_seq integer NOT NULL,
    tenant_id character varying(64) NOT NULL,
    purpose character varying(64) NOT NULL,
    template_key character varying(255),
    document_ref character varying(255) NOT NULL,
    digest_hex character varying(64),
    published_ref character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: reg_maint_plan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_maint_plan (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    asset_id character varying(64) NOT NULL,
    plan_key character varying(64) NOT NULL,
    trigger_type character varying(64) NOT NULL,
    interval_days integer,
    meter_type character varying(64),
    meter_interval numeric(24,6),
    lead_days integer NOT NULL,
    work_type character varying(64) NOT NULL,
    task_json text,
    last_done_at timestamp with time zone,
    last_done_meter numeric(24,6),
    next_due_at timestamp with time zone,
    next_due_meter numeric(24,6),
    status character varying(64) NOT NULL,
    version bigint NOT NULL
);


--
-- Name: reg_match_candidate; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_match_candidate (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    party_a character varying(64) NOT NULL,
    party_b character varying(64) NOT NULL,
    score numeric(12,6) NOT NULL,
    decision character varying(64) NOT NULL,
    rule_key character varying(64) NOT NULL,
    details_json text,
    status character varying(64) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    resolved_at timestamp with time zone,
    resolved_by character varying(255)
);


--
-- Name: reg_merge_event; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_merge_event (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    survivor_id character varying(64) NOT NULL,
    merged_id character varying(64) NOT NULL,
    status character varying(64) NOT NULL,
    survivor_before_json text NOT NULL,
    merged_before_json text NOT NULL,
    survivor_after_json text NOT NULL,
    moved_json text NOT NULL,
    reason character varying(255),
    candidate_id character varying(64),
    merged_at timestamp with time zone NOT NULL,
    merged_by character varying(255) NOT NULL,
    unmerged_at timestamp with time zone,
    unmerged_by character varying(255),
    unmerge_reason character varying(255)
);


--
-- Name: reg_meter; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_meter (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    asset_id character varying(64) NOT NULL,
    meter_type character varying(64) NOT NULL,
    unit character varying(64),
    cumulative smallint NOT NULL,
    rollover_at numeric(24,6),
    total_value numeric(24,6) NOT NULL,
    last_no numeric(24,6),
    last_read_at timestamp with time zone,
    version bigint NOT NULL
);


--
-- Name: reg_meter_reading; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_meter_reading (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    meter_id character varying(64) NOT NULL,
    reading numeric(24,6) NOT NULL,
    delta numeric(24,6) NOT NULL,
    total_after numeric(24,6) NOT NULL,
    read_at timestamp with time zone NOT NULL,
    source character varying(64),
    status character varying(64) NOT NULL,
    note character varying(255),
    recorded_at timestamp with time zone NOT NULL,
    recorded_by character varying(255) NOT NULL
);


--
-- Name: reg_number_allocation; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_number_allocation (
    tenant_id character varying(64) NOT NULL,
    series_key character varying(64) NOT NULL,
    scope_key character varying(255) NOT NULL,
    period_key character varying(64) NOT NULL,
    seq_value bigint NOT NULL,
    formatted character varying(255) NOT NULL,
    status character varying(64) NOT NULL,
    ref_type character varying(64),
    ref_id character varying(255),
    allocated_at timestamp with time zone NOT NULL,
    allocated_by character varying(255) NOT NULL,
    void_reason character varying(255),
    voided_by character varying(255)
);


--
-- Name: reg_number_counter; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_number_counter (
    tenant_id character varying(64) NOT NULL,
    series_key character varying(64) NOT NULL,
    scope_key character varying(255) NOT NULL,
    period_key character varying(64) NOT NULL,
    next_value bigint NOT NULL,
    closed_flag smallint NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: reg_number_series; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_number_series (
    tenant_id character varying(64) NOT NULL,
    series_key character varying(64) NOT NULL,
    version integer NOT NULL,
    definition_json text NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    updated_by character varying(255) NOT NULL
);


--
-- Name: reg_object; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_object (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    type_key character varying(64) NOT NULL,
    type_version integer NOT NULL,
    kind character varying(64) NOT NULL,
    object_number character varying(255),
    display_name character varying(255),
    state character varying(64) NOT NULL,
    state_reason character varying(255),
    state_until timestamp with time zone,
    version bigint NOT NULL,
    valid_from timestamp with time zone,
    valid_to timestamp with time zone,
    renewal_due_at timestamp with time zone,
    renewal_count integer NOT NULL,
    holder_party_id character varying(64),
    subject_ref character varying(255),
    parent_id character varying(64),
    external_ref character varying(255),
    attrs_json text,
    created_at timestamp with time zone NOT NULL,
    created_by character varying(255) NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    updated_by character varying(255) NOT NULL
);


--
-- Name: reg_object_type; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_object_type (
    tenant_id character varying(64) NOT NULL,
    type_key character varying(64) NOT NULL,
    version integer NOT NULL,
    kind character varying(64) NOT NULL,
    status character varying(64) NOT NULL,
    definition_json text NOT NULL,
    effective_from timestamp with time zone NOT NULL,
    created_at timestamp with time zone NOT NULL,
    created_by character varying(255) NOT NULL
);


--
-- Name: reg_object_version; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_object_version (
    object_id character varying(64) NOT NULL,
    version bigint NOT NULL,
    tenant_id character varying(64) NOT NULL,
    change_type character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    reason character varying(255),
    valid_from timestamp with time zone,
    valid_to timestamp with time zone,
    holder_party_id character varying(64),
    attrs_json text,
    audit_event_id character varying(64),
    changed_at timestamp with time zone NOT NULL,
    changed_by character varying(255) NOT NULL
);


--
-- Name: reg_party; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_party (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    party_kind character varying(64) NOT NULL,
    status character varying(64) NOT NULL,
    merged_into character varying(64),
    display_name character varying(255) NOT NULL,
    name_json text,
    birth_date character varying(64),
    gender character varying(64),
    attrs_json text,
    source character varying(64),
    source_priority integer NOT NULL,
    version bigint NOT NULL,
    created_at timestamp with time zone NOT NULL,
    created_by character varying(255) NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    updated_by character varying(255) NOT NULL
);


--
-- Name: reg_party_address; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_party_address (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    party_id character varying(64) NOT NULL,
    address_type character varying(64) NOT NULL,
    address_json text NOT NULL,
    geometry_ref character varying(255),
    primary_flag smallint NOT NULL,
    valid_from timestamp with time zone,
    valid_to timestamp with time zone,
    status character varying(64) NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: reg_party_block; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_party_block (
    tenant_id character varying(64) NOT NULL,
    block_key character varying(255) NOT NULL,
    party_id character varying(64) NOT NULL
);


--
-- Name: reg_party_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_party_config (
    tenant_id character varying(64) NOT NULL,
    config_kind character varying(64) NOT NULL,
    config_key character varying(64) NOT NULL,
    version bigint NOT NULL,
    status character varying(64) NOT NULL,
    definition_json text NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    updated_by character varying(255) NOT NULL
);


--
-- Name: reg_party_identifier; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_party_identifier (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    party_id character varying(64) NOT NULL,
    id_type character varying(64) NOT NULL,
    value_normalized character varying(255),
    value_hash character varying(64) NOT NULL,
    value_masked character varying(64),
    vault_ref character varying(255),
    issuer character varying(255),
    valid_from timestamp with time zone,
    valid_to timestamp with time zone,
    verified_flag smallint NOT NULL,
    status character varying(64) NOT NULL,
    moved_from_party character varying(64),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: reg_party_relationship; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_party_relationship (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    from_party character varying(64) NOT NULL,
    to_party character varying(64) NOT NULL,
    rel_type character varying(64) NOT NULL,
    status character varying(64) NOT NULL,
    valid_from timestamp with time zone,
    valid_to timestamp with time zone,
    attrs_json text,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: reg_party_snapshot; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_party_snapshot (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    party_id character varying(64) NOT NULL,
    reference character varying(255) NOT NULL,
    purpose character varying(64),
    snapshot_json text NOT NULL,
    digest bytea NOT NULL,
    taken_at timestamp with time zone NOT NULL,
    taken_by character varying(255) NOT NULL
);


--
-- Name: reg_register_book; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_register_book (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    register_key character varying(64) NOT NULL,
    scope_key character varying(255) NOT NULL,
    period_key character varying(64) NOT NULL,
    status character varying(64) NOT NULL,
    entry_count bigint NOT NULL,
    head_hash bytea,
    opened_at timestamp with time zone NOT NULL,
    closed_at timestamp with time zone,
    closed_by character varying(255),
    close_digest bytea
);


--
-- Name: reg_register_def; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_register_def (
    tenant_id character varying(64) NOT NULL,
    register_key character varying(64) NOT NULL,
    version integer NOT NULL,
    definition_json text NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    updated_by character varying(255) NOT NULL
);


--
-- Name: reg_register_entry; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_register_entry (
    book_id character varying(64) NOT NULL,
    entry_no bigint NOT NULL,
    tenant_id character varying(64) NOT NULL,
    entry_number character varying(255) NOT NULL,
    entry_type character varying(64) NOT NULL,
    corrects_entry_no bigint,
    columns_json text NOT NULL,
    ref_type character varying(64),
    ref_id character varying(255),
    made_by character varying(255) NOT NULL,
    countersigned_by character varying(255),
    recorded_at timestamp with time zone NOT NULL,
    prev_hash bytea NOT NULL,
    entry_hash bytea NOT NULL,
    audit_event_id character varying(64) NOT NULL
);


--
-- Name: reg_verification; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_verification (
    code_hash character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    target_kind character varying(64) NOT NULL,
    target_id character varying(64) NOT NULL,
    status character varying(64) NOT NULL,
    issued_at timestamp with time zone NOT NULL,
    superseded_at timestamp with time zone
);


--
-- Name: reg_work_order; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reg_work_order (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    wo_number character varying(255) NOT NULL,
    gen_key character varying(255) NOT NULL,
    asset_id character varying(64) NOT NULL,
    plan_id character varying(64),
    work_type character varying(64) NOT NULL,
    priority character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    description character varying(255),
    reported_by character varying(255),
    reported_at timestamp with time zone NOT NULL,
    due_at timestamp with time zone,
    assigned_to character varying(255),
    started_at timestamp with time zone,
    completed_at timestamp with time zone,
    closed_at timestamp with time zone,
    downtime_start timestamp with time zone,
    downtime_end timestamp with time zone,
    meter_at_done numeric(24,6),
    cost bigint,
    currency character varying(64),
    findings_json text,
    parts_json text,
    evidence_json text,
    version bigint NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    updated_by character varying(255) NOT NULL
);


--
-- Name: res_allotment; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_allotment (
    tenant_id character varying(64) NOT NULL,
    allotment_id character varying(64) NOT NULL,
    allotment_ref character varying(64) NOT NULL,
    resource_id character varying(64) NOT NULL,
    unit_no integer NOT NULL,
    holder_id character varying(64) NOT NULL,
    beneficiary_id character varying(64),
    waitlist_id character varying(64),
    state character varying(64) NOT NULL,
    valid_from timestamp with time zone NOT NULL,
    valid_to timestamp with time zone,
    vacate_due_at timestamp with time zone,
    vacated_at timestamp with time zone,
    order_ref character varying(255),
    tariff_code character varying(64),
    charge_amount character varying(64),
    currency character varying(64),
    charge_ref character varying(64),
    state_reason character varying(255),
    attributes_json text,
    row_version bigint NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: res_blackout; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_blackout (
    tenant_id character varying(64) NOT NULL,
    blackout_id character varying(64) NOT NULL,
    calendar_id character varying(64),
    resource_id character varying(64),
    kind character varying(64) NOT NULL,
    starts_at timestamp with time zone NOT NULL,
    ends_at timestamp with time zone NOT NULL,
    reason character varying(255),
    created_by character varying(64),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: res_booking; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_booking (
    tenant_id character varying(64) NOT NULL,
    booking_id character varying(64) NOT NULL,
    booking_ref character varying(64) NOT NULL,
    resource_id character varying(64) NOT NULL,
    type_id character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    requester_id character varying(64) NOT NULL,
    beneficiary_id character varying(64),
    party_ref character varying(255),
    purpose character varying(255),
    entitlement_class character varying(64),
    priority_level integer NOT NULL,
    quantity integer NOT NULL,
    starts_at timestamp with time zone NOT NULL,
    ends_at timestamp with time zone NOT NULL,
    hold_expires_at timestamp with time zone,
    tariff_code character varying(64),
    charge_amount character varying(64),
    refund_amount character varying(64),
    currency character varying(64),
    charge_ref character varying(64),
    business_key character varying(255),
    process_ref character varying(64),
    recurrence_id character varying(64),
    waitlist_id character varying(64),
    bumped_by character varying(64),
    state_reason character varying(255),
    attributes_json text,
    row_version bigint NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: res_booking_seq; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_booking_seq (
    tenant_id character varying(64) NOT NULL,
    series character varying(64) NOT NULL,
    period character varying(64) NOT NULL,
    last_no bigint NOT NULL
);


--
-- Name: res_calendar; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_calendar (
    tenant_id character varying(64) NOT NULL,
    calendar_id character varying(64) NOT NULL,
    name character varying(255) NOT NULL,
    zone_id character varying(64) NOT NULL,
    business_cal_id character varying(64),
    hours_json text NOT NULL,
    closed_on_holidays smallint NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: res_call_event; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_call_event (
    event_id bigint NOT NULL,
    tenant_id character varying(64) NOT NULL,
    service_point_id character varying(64) NOT NULL,
    token_id character varying(64) NOT NULL,
    counter_id character varying(64),
    kind character varying(64) NOT NULL,
    actor_id character varying(64),
    detail character varying(255),
    at_time timestamp with time zone NOT NULL
);


--
-- Name: res_call_event_event_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.res_call_event ALTER COLUMN event_id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.res_call_event_event_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: res_claim; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_claim (
    tenant_id character varying(64) NOT NULL,
    resource_id character varying(64) NOT NULL,
    slot_key bigint NOT NULL,
    unit_no integer NOT NULL,
    booking_id character varying(64) NOT NULL
);


--
-- Name: res_counter; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_counter (
    tenant_id character varying(64) NOT NULL,
    counter_id character varying(64) NOT NULL,
    service_point_id character varying(64) NOT NULL,
    name character varying(255) NOT NULL,
    status character varying(64) NOT NULL,
    operator_id character varying(64),
    current_token_id character varying(64),
    row_version bigint NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: res_counter_skill; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_counter_skill (
    tenant_id character varying(64) NOT NULL,
    counter_id character varying(64) NOT NULL,
    skill character varying(64) NOT NULL
);


--
-- Name: res_coverage_demand; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_coverage_demand (
    tenant_id character varying(64) NOT NULL,
    demand_id character varying(64) NOT NULL,
    period_id character varying(64) NOT NULL,
    shift_id character varying(64) NOT NULL,
    skill character varying(64),
    weekdays character varying(64),
    duty_day character varying(64),
    required_count integer NOT NULL,
    duty_seat_id character varying(64),
    location_id character varying(64)
);


--
-- Name: res_draw; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_draw (
    tenant_id character varying(64) NOT NULL,
    draw_id character varying(64) NOT NULL,
    scope_key character varying(255) NOT NULL,
    seed character varying(255) NOT NULL,
    algorithm character varying(64) NOT NULL,
    entrants_hash character varying(64) NOT NULL,
    entrant_count integer NOT NULL,
    result_json text NOT NULL,
    drawn_by character varying(64) NOT NULL,
    drawn_at timestamp with time zone NOT NULL
);


--
-- Name: res_event; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_event (
    event_id bigint NOT NULL,
    tenant_id character varying(64) NOT NULL,
    entity_type character varying(64) NOT NULL,
    entity_id character varying(64) NOT NULL,
    event_type character varying(64) NOT NULL,
    actor_id character varying(64),
    reason character varying(255),
    authority_ref character varying(255),
    payload_json text,
    at_time timestamp with time zone NOT NULL
);


--
-- Name: res_event_event_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.res_event ALTER COLUMN event_id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.res_event_event_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: res_person_claim; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_person_claim (
    tenant_id character varying(64) NOT NULL,
    person_id character varying(64) NOT NULL,
    hour_key bigint NOT NULL,
    assignment_id character varying(64) NOT NULL
);


--
-- Name: res_resource; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_resource (
    tenant_id character varying(64) NOT NULL,
    resource_id character varying(64) NOT NULL,
    type_id character varying(64) NOT NULL,
    code character varying(64) NOT NULL,
    name character varying(255) NOT NULL,
    parent_id character varying(64),
    tree_path character varying(255) NOT NULL,
    org_unit_id character varying(64),
    location_id character varying(64),
    geo_lat character varying(64),
    geo_lon character varying(64),
    capacity integer NOT NULL,
    unit_label character varying(64),
    calendar_id character varying(64),
    status character varying(64) NOT NULL,
    attributes_json text,
    row_version bigint NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: res_resource_attr; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_resource_attr (
    tenant_id character varying(64) NOT NULL,
    resource_id character varying(64) NOT NULL,
    attr_name character varying(64) NOT NULL,
    attr_value character varying(255) NOT NULL
);


--
-- Name: res_roster_assignment; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_roster_assignment (
    tenant_id character varying(64) NOT NULL,
    assignment_id character varying(64) NOT NULL,
    period_id character varying(64) NOT NULL,
    person_id character varying(64) NOT NULL,
    seat_id character varying(64),
    shift_id character varying(64) NOT NULL,
    duty_day character varying(64) NOT NULL,
    starts_at timestamp with time zone NOT NULL,
    ends_at timestamp with time zone NOT NULL,
    kind character varying(64) NOT NULL,
    demand_id character varying(64),
    duty_seat_id character varying(64),
    location_id character varying(64),
    state character varying(64) NOT NULL,
    posting_ref character varying(64),
    attendance character varying(64),
    swapped_from character varying(64),
    row_version bigint NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: res_roster_member; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_roster_member (
    tenant_id character varying(64) NOT NULL,
    period_id character varying(64) NOT NULL,
    person_id character varying(64) NOT NULL,
    seat_id character varying(64),
    skills character varying(255),
    rotation_id character varying(64),
    rotation_offset integer NOT NULL,
    attributes_json text
);


--
-- Name: res_roster_period; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_roster_period (
    tenant_id character varying(64) NOT NULL,
    period_id character varying(64) NOT NULL,
    unit_id character varying(64) NOT NULL,
    name character varying(255) NOT NULL,
    first_day character varying(64) NOT NULL,
    last_day character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    seed character varying(255),
    constraints_json text,
    process_ref character varying(64),
    generated_at timestamp with time zone,
    published_at timestamp with time zone,
    published_by character varying(64),
    row_version bigint NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: res_rotation; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_rotation (
    tenant_id character varying(64) NOT NULL,
    rotation_id character varying(64) NOT NULL,
    name character varying(255) NOT NULL,
    cycle_json text NOT NULL
);


--
-- Name: res_service_point; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_service_point (
    tenant_id character varying(64) NOT NULL,
    service_point_id character varying(64) NOT NULL,
    name character varying(255) NOT NULL,
    resource_id character varying(64),
    calendar_id character varying(64),
    token_prefix character varying(64),
    sla_minutes integer NOT NULL,
    priority_decision character varying(64),
    routing_decision character varying(64),
    config_json text,
    status character varying(64) NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: res_shift_template; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_shift_template (
    tenant_id character varying(64) NOT NULL,
    shift_id character varying(64) NOT NULL,
    code character varying(64) NOT NULL,
    name character varying(255) NOT NULL,
    from_time character varying(64) NOT NULL,
    duration_minutes integer NOT NULL,
    night_flag smallint NOT NULL,
    skills character varying(255),
    zone_id character varying(64) NOT NULL,
    attributes_json text
);


--
-- Name: res_slot_template; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_slot_template (
    tenant_id character varying(64) NOT NULL,
    template_id character varying(64) NOT NULL,
    resource_id character varying(64) NOT NULL,
    weekdays character varying(64) NOT NULL,
    from_time character varying(64) NOT NULL,
    to_time character varying(64) NOT NULL,
    slot_minutes integer NOT NULL,
    units_per_slot integer NOT NULL,
    valid_from character varying(64),
    valid_to character varying(64),
    attributes_json text
);


--
-- Name: res_swap_request; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_swap_request (
    tenant_id character varying(64) NOT NULL,
    swap_id character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    assignment_id character varying(64) NOT NULL,
    requester_id character varying(64) NOT NULL,
    counterpart_id character varying(64) NOT NULL,
    counterpart_assignment_id character varying(64),
    state character varying(64) NOT NULL,
    reason character varying(255),
    decided_by character varying(64),
    process_ref character varying(64),
    row_version bigint NOT NULL,
    created_at timestamp with time zone NOT NULL,
    decided_at timestamp with time zone
);


--
-- Name: res_sweep_lease; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_sweep_lease (
    tenant_id character varying(64) NOT NULL,
    sweeper character varying(64) NOT NULL,
    owner_node character varying(255) NOT NULL,
    lease_until timestamp with time zone NOT NULL,
    fencing bigint NOT NULL,
    last_started_at timestamp with time zone,
    last_finished_at timestamp with time zone,
    last_count integer
);


--
-- Name: res_token; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_token (
    tenant_id character varying(64) NOT NULL,
    token_id character varying(64) NOT NULL,
    service_point_id character varying(64) NOT NULL,
    day_key character varying(64) NOT NULL,
    token_no integer NOT NULL,
    display_no character varying(64) NOT NULL,
    channel character varying(64) NOT NULL,
    booking_id character varying(64),
    party_id character varying(64),
    priority_class character varying(64),
    priority_level integer NOT NULL,
    skill character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    counter_id character varying(64),
    transferred_from character varying(64),
    recall_count integer NOT NULL,
    issued_at timestamp with time zone NOT NULL,
    queued_at timestamp with time zone NOT NULL,
    called_at timestamp with time zone,
    serve_started_at timestamp with time zone,
    served_at timestamp with time zone,
    sla_due_at timestamp with time zone,
    outcome character varying(64),
    attributes_json text,
    row_version bigint NOT NULL
);


--
-- Name: res_token_seq; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_token_seq (
    tenant_id character varying(64) NOT NULL,
    service_point_id character varying(64) NOT NULL,
    day_key character varying(64) NOT NULL,
    series character varying(64) NOT NULL,
    last_no bigint NOT NULL
);


--
-- Name: res_type; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_type (
    tenant_id character varying(64) NOT NULL,
    type_id character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    definition_json text NOT NULL,
    def_version bigint NOT NULL,
    status character varying(64) NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: res_waitlist; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.res_waitlist (
    tenant_id character varying(64) NOT NULL,
    entry_id character varying(64) NOT NULL,
    scope_key character varying(255) NOT NULL,
    type_id character varying(64) NOT NULL,
    resource_id character varying(64),
    requester_id character varying(64) NOT NULL,
    beneficiary_id character varying(64),
    category character varying(64),
    priority_level integer NOT NULL,
    priority_score bigint NOT NULL,
    seniority_at timestamp with time zone,
    wanted_from timestamp with time zone,
    wanted_to timestamp with time zone,
    quantity integer NOT NULL,
    state character varying(64) NOT NULL,
    offer_expires_at timestamp with time zone,
    booking_id character varying(64),
    allotment_id character varying(64),
    draw_id character varying(64),
    draw_position integer,
    attributes_json text,
    row_version bigint NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: rest_blob; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.rest_blob (
    tenant_id character varying(64) NOT NULL,
    blob_id character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    owner_ref character varying(255),
    file_name character varying(255),
    content_type character varying(255),
    size_bytes bigint NOT NULL,
    sha256 character varying(64) NOT NULL,
    content bytea NOT NULL,
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: rest_document; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.rest_document (
    tenant_id character varying(64) NOT NULL,
    kind character varying(64) NOT NULL,
    doc_id character varying(64) NOT NULL,
    doc_key character varying(255),
    revision bigint NOT NULL,
    state character varying(32),
    owner_id character varying(255),
    ref_id character varying(255),
    body text NOT NULL,
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: root_seq; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.root_seq (
    tenant_id character varying(64) NOT NULL,
    root_id character varying(64) NOT NULL,
    next_outbox_seq bigint NOT NULL,
    next_audit_seq bigint NOT NULL,
    audit_head_hash bytea
);


--
-- Name: sangam_engine_incident; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sangam_engine_incident (
    incident_id character varying(64) NOT NULL,
    tenant_id character varying(64),
    incident_type character varying(64) NOT NULL,
    root_id character varying(64),
    process_instance_id character varying(64),
    execution_id character varying(64),
    activity_id character varying(255),
    process_definition_id character varying(255),
    configuration character varying(255),
    engine_work_id character varying(64),
    operation_id character varying(64),
    message text,
    state character varying(64) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    closed_at timestamp with time zone,
    close_reason character varying(32)
);


--
-- Name: sangam_feel_binding; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sangam_feel_binding (
    definition_id character varying(64) NOT NULL,
    definition_key character varying(255),
    definition_kind character varying(32) NOT NULL,
    deployment_id character varying(64),
    feel_engine character varying(255) NOT NULL,
    recorded_at timestamp with time zone NOT NULL
);


--
-- Name: sangam_fetch_lock; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sangam_fetch_lock (
    topic character varying(255) NOT NULL
);


--
-- Name: sangam_lease; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sangam_lease (
    work_id character varying(64) NOT NULL,
    tenant_id character varying(64),
    topic character varying(255),
    root_id character varying(64),
    operation_id character varying(64),
    lock_version bigint NOT NULL,
    attempt_id character varying(64),
    attempt_no integer NOT NULL,
    worker_id character varying(255),
    expires_at_ms bigint,
    state character varying(64) NOT NULL,
    cancel_requested smallint NOT NULL,
    capability_class character varying(32),
    exclusive_scope character varying(255),
    updated_at_ms bigint NOT NULL
);


--
-- Name: sangam_pause; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sangam_pause (
    process_instance_id character varying(64) NOT NULL,
    tenant_id character varying(64),
    paused_at_ms bigint NOT NULL,
    paused_by character varying(255) NOT NULL,
    reason character varying(1000),
    total_paused_ms bigint NOT NULL,
    state character varying(64) NOT NULL,
    resumed_at_ms bigint
);


--
-- Name: sangam_timer_guard; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sangam_timer_guard (
    series_key character varying(255) NOT NULL,
    tenant_id character varying(64),
    process_definition_key character varying(255),
    activity_id character varying(255),
    last_fired_interval bigint NOT NULL,
    last_fired_due_ms bigint NOT NULL,
    fire_count bigint NOT NULL,
    suppressed_count bigint NOT NULL,
    catch_up_policy character varying(32) NOT NULL,
    updated_at_ms bigint NOT NULL
);


--
-- Name: sec_api_token; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_api_token (
    token_id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    owner_person_id character varying(64) NOT NULL,
    name character varying(255),
    secret_hash character varying(64) NOT NULL,
    scopes text NOT NULL,
    created_at timestamp with time zone NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    last_used_at timestamp with time zone,
    revoked_at timestamp with time zone,
    created_by character varying(255)
);


--
-- Name: sec_approval; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_approval (
    tenant_id character varying(64) NOT NULL,
    approval_id character varying(64) NOT NULL,
    case_id character varying(255) NOT NULL,
    task_id character varying(64),
    task_version bigint NOT NULL,
    payload_hash character varying(64) NOT NULL,
    material text NOT NULL,
    approver_person_id character varying(64) NOT NULL,
    approver_seat_id character varying(64),
    acted_for_seat_id character varying(64),
    rule_ref character varying(255),
    power_limit character varying(40),
    status character varying(16) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    invalidated_at timestamp with time zone,
    invalidated_reason character varying(1000)
);


--
-- Name: sec_break_glass; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_break_glass (
    tenant_id character varying(64) NOT NULL,
    grant_id character varying(64) NOT NULL,
    token_class character varying(64) NOT NULL,
    holder_person_id character varying(64) NOT NULL,
    requested_by character varying(255) NOT NULL,
    reason text NOT NULL,
    status character varying(16) NOT NULL,
    required_approvals integer NOT NULL,
    approvals text NOT NULL,
    valid_minutes integer NOT NULL,
    token_id character varying(64),
    requested_at timestamp with time zone NOT NULL,
    issued_at timestamp with time zone,
    expires_at timestamp with time zone,
    first_used_at timestamp with time zone,
    last_used_at timestamp with time zone,
    use_count bigint NOT NULL,
    review_status character varying(16) NOT NULL,
    reviewed_by character varying(255),
    review_outcome character varying(16),
    review_notes text,
    reviewed_at timestamp with time zone
);


--
-- Name: sec_bulk_plan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_bulk_plan (
    tenant_id character varying(64) NOT NULL,
    plan_id character varying(64) NOT NULL,
    operation character varying(64) NOT NULL,
    resource_type character varying(64) NOT NULL,
    item_count bigint NOT NULL,
    count_capped smallint NOT NULL,
    requested_by character varying(255) NOT NULL,
    reason character varying(1000) NOT NULL,
    status character varying(32) NOT NULL,
    approved_by character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: sec_case_actor; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_case_actor (
    tenant_id character varying(64) NOT NULL,
    case_id character varying(255) NOT NULL,
    duty character varying(32) NOT NULL,
    person_id character varying(64) NOT NULL,
    seat_id character varying(64) NOT NULL,
    acted_for_seat_id character varying(64),
    task_id character varying(64),
    exception_id character varying(64),
    acted_at timestamp with time zone NOT NULL
);


--
-- Name: sec_client_jti; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_client_jti (
    replay_key bytea NOT NULL,
    issuer character varying(1000) NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    first_used_at timestamp with time zone NOT NULL
);


--
-- Name: sec_field_rule; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_field_rule (
    tenant_id character varying(64) NOT NULL,
    resource_type character varying(64) NOT NULL,
    scope_key character varying(255) NOT NULL,
    field_name character varying(255) NOT NULL,
    required_perm character varying(32) NOT NULL
);


--
-- Name: sec_group; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_group (
    tenant_id character varying(64) NOT NULL,
    group_id character varying(255) NOT NULL,
    name character varying(255),
    external_ref character varying(255),
    source character varying(16) NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: sec_group_member; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_group_member (
    tenant_id character varying(64) NOT NULL,
    group_id character varying(255) NOT NULL,
    person_id character varying(64) NOT NULL,
    source character varying(16) NOT NULL,
    added_at timestamp with time zone NOT NULL
);


--
-- Name: sec_leave; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_leave (
    tenant_id character varying(64) NOT NULL,
    leave_id character varying(64) NOT NULL,
    person_id character varying(64) NOT NULL,
    valid_from timestamp with time zone NOT NULL,
    valid_to timestamp with time zone NOT NULL,
    substitute_person_id character varying(64),
    requested_by character varying(255),
    approved_by character varying(255),
    status character varying(16) NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: sec_org_level; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_org_level (
    tenant_id character varying(64) NOT NULL,
    level_no integer NOT NULL,
    level_type character varying(64) NOT NULL
);


--
-- Name: sec_org_unit; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_org_unit (
    tenant_id character varying(64) NOT NULL,
    unit_id character varying(64) NOT NULL,
    level_type character varying(64) NOT NULL,
    level_no integer NOT NULL,
    name_en character varying(255),
    name_hi character varying(255),
    head_seat_id character varying(64),
    status character varying(16) NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: sec_org_unit_name; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_org_unit_name (
    tenant_id character varying(64) NOT NULL,
    unit_id character varying(64) NOT NULL,
    valid_from timestamp with time zone NOT NULL,
    valid_to timestamp with time zone,
    name_en character varying(255) NOT NULL,
    name_hi character varying(255),
    order_ref character varying(255),
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: sec_org_unit_parent; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_org_unit_parent (
    tenant_id character varying(64) NOT NULL,
    unit_id character varying(64) NOT NULL,
    parent_id character varying(64),
    valid_from timestamp with time zone NOT NULL,
    valid_to timestamp with time zone
);


--
-- Name: sec_person; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_person (
    tenant_id character varying(64) NOT NULL,
    person_id character varying(64) NOT NULL,
    display_name character varying(255),
    external_subject character varying(255),
    email character varying(255),
    status character varying(16) NOT NULL,
    source character varying(16) DEFAULT 'LOCAL'::character varying NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: sec_policy; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_policy (
    tenant_id character varying(64) NOT NULL,
    policy_id character varying(64) NOT NULL,
    name character varying(255),
    effect character varying(8) NOT NULL,
    resource_type character varying(64) NOT NULL,
    resource_id character varying(255) NOT NULL,
    definition text NOT NULL,
    status character varying(16) NOT NULL,
    version bigint NOT NULL,
    updated_by character varying(255),
    updated_at timestamp with time zone
);


--
-- Name: sec_policy_change; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_policy_change (
    tenant_id character varying(64) NOT NULL,
    change_id character varying(64) NOT NULL,
    policy_id character varying(64) NOT NULL,
    operation character varying(16) NOT NULL,
    definition text NOT NULL,
    requested_by character varying(255) NOT NULL,
    requested_at timestamp with time zone NOT NULL,
    status character varying(16) NOT NULL,
    decided_by character varying(255),
    decided_at timestamp with time zone,
    reason character varying(1000),
    decision_reason character varying(1000)
);


--
-- Name: sec_posting; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_posting (
    tenant_id character varying(64) NOT NULL,
    posting_id character varying(64) NOT NULL,
    seat_id character varying(64) NOT NULL,
    person_id character varying(64) NOT NULL,
    kind character varying(32) NOT NULL,
    valid_from timestamp with time zone NOT NULL,
    valid_to timestamp with time zone,
    order_ref character varying(255),
    power_cap character varying(40),
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL,
    revoked_at timestamp with time zone,
    expiry_notified smallint NOT NULL
);


--
-- Name: sec_power_table; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_power_table (
    tenant_id character varying(64) NOT NULL,
    table_key character varying(64) NOT NULL,
    version integer NOT NULL,
    status character varying(16) NOT NULL,
    effective_from timestamp with time zone NOT NULL,
    effective_to timestamp with time zone,
    dmn_xml text NOT NULL,
    dmn_hash character varying(64) NOT NULL,
    decision_id character varying(255) NOT NULL,
    authority_ref character varying(1000),
    change_note character varying(1000),
    author character varying(255) NOT NULL,
    approver character varying(255),
    created_at timestamp with time zone NOT NULL,
    published_at timestamp with time zone,
    name character varying(255),
    test_cases text,
    deployment_id character varying(64),
    row_revision bigint
);


--
-- Name: sec_privilege; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_privilege (
    tenant_id character varying(64) NOT NULL,
    privilege_id character varying(64) NOT NULL,
    name character varying(255)
);


--
-- Name: sec_privilege_mapping; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_privilege_mapping (
    tenant_id character varying(64) NOT NULL,
    privilege_id character varying(64) NOT NULL,
    principal_id character varying(255) NOT NULL,
    deny_flag smallint NOT NULL
);


--
-- Name: sec_reencrypt_progress; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_reencrypt_progress (
    tenant_id character varying(64) NOT NULL,
    source character varying(64) NOT NULL,
    target_key_id character varying(80) NOT NULL,
    status character varying(16) NOT NULL,
    last_key character varying(255),
    scanned bigint NOT NULL,
    rewritten bigint NOT NULL,
    failed bigint NOT NULL,
    started_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    finished_at timestamp with time zone
);


--
-- Name: sec_role; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_role (
    tenant_id character varying(64) NOT NULL,
    role_id character varying(64) NOT NULL,
    name character varying(255),
    rules text NOT NULL,
    updated_by character varying(255),
    updated_at timestamp with time zone
);


--
-- Name: sec_role_binding; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_role_binding (
    tenant_id character varying(64) NOT NULL,
    binding_id character varying(64) NOT NULL,
    role_id character varying(64) NOT NULL,
    member_id character varying(255) NOT NULL,
    valid_from timestamp with time zone NOT NULL,
    valid_to timestamp with time zone,
    created_by character varying(255)
);


--
-- Name: sec_scim_resource; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_scim_resource (
    tenant_id character varying(64) NOT NULL,
    resource_type character varying(16) NOT NULL,
    resource_id character varying(255) NOT NULL,
    user_name character varying(255),
    display_name character varying(255),
    name_key character varying(255) NOT NULL,
    external_id character varying(255),
    external_key character varying(255) NOT NULL,
    attributes text,
    version bigint NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    person_id character varying(64),
    CONSTRAINT ck_sec_scim_resource_type CHECK (((resource_type)::text = ANY ((ARRAY['USER'::character varying, 'GROUP'::character varying])::text[])))
);


--
-- Name: sec_seat; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_seat (
    tenant_id character varying(64) NOT NULL,
    seat_id character varying(64) NOT NULL,
    designation character varying(255) NOT NULL,
    rank_no integer NOT NULL,
    pool_flag smallint NOT NULL,
    escalation_seat_id character varying(64),
    status character varying(16) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    abolished_at timestamp with time zone
);


--
-- Name: sec_seat_placement; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_seat_placement (
    tenant_id character varying(64) NOT NULL,
    seat_id character varying(64) NOT NULL,
    unit_id character varying(64) NOT NULL,
    valid_from timestamp with time zone NOT NULL,
    valid_to timestamp with time zone
);


--
-- Name: sec_sod_exception; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_sod_exception (
    tenant_id character varying(64) NOT NULL,
    exception_id character varying(64) NOT NULL,
    case_id character varying(255) NOT NULL,
    person_id character varying(64) NOT NULL,
    seat_id character varying(64),
    duty character varying(32) NOT NULL,
    reason character varying(1000) NOT NULL,
    requested_by character varying(255) NOT NULL,
    status character varying(16) NOT NULL,
    approved_by character varying(255),
    approver_seat_id character varying(64),
    approval_reason character varying(1000),
    expires_at timestamp with time zone,
    decided_at timestamp with time zone,
    used_at timestamp with time zone,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: sec_tenant; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_tenant (
    tenant_id character varying(64) NOT NULL,
    name_en character varying(255) NOT NULL,
    name_hi character varying(255),
    name_local character varying(255),
    hosting_profile character varying(64),
    status character varying(16) NOT NULL,
    config text NOT NULL,
    quotas text NOT NULL,
    four_eyes smallint NOT NULL,
    created_at timestamp with time zone NOT NULL,
    activated_at timestamp with time zone,
    isolation character varying(16) DEFAULT 'SHARED'::character varying NOT NULL,
    CONSTRAINT ck_sec_tenant_isolation CHECK (((isolation)::text = ANY ((ARRAY['SHARED'::character varying, 'SCHEMA'::character varying, 'DATABASE'::character varying])::text[])))
);


--
-- Name: sec_tenant_checklist; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_tenant_checklist (
    tenant_id character varying(64) NOT NULL,
    item character varying(64) NOT NULL,
    evidence_ref character varying(1000),
    recorded_by character varying(255),
    recorded_at timestamp with time zone
);


--
-- Name: sec_tenant_key; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_tenant_key (
    tenant_id character varying(64) NOT NULL,
    key_id character varying(80) NOT NULL,
    version integer NOT NULL,
    status character varying(16) NOT NULL,
    kek_id character varying(64) NOT NULL,
    wrapped_key character varying(255),
    created_at timestamp with time zone NOT NULL,
    retired_at timestamp with time zone,
    destroyed_at timestamp with time zone
);


--
-- Name: sec_tenant_quota_window; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_tenant_quota_window (
    tenant_id character varying(64) NOT NULL,
    quota_name character varying(64) NOT NULL,
    window_start bigint NOT NULL,
    used bigint NOT NULL,
    refused smallint NOT NULL
);


--
-- Name: sec_worker_binding; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sec_worker_binding (
    tenant_id character varying(64) NOT NULL,
    worker_person_id character varying(64) NOT NULL,
    topic character varying(255) NOT NULL,
    created_by character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: shared_deployment; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.shared_deployment (
    deployment_id character varying(64) NOT NULL,
    registered_by character varying(255) NOT NULL,
    reason text NOT NULL,
    registered_at timestamp with time zone NOT NULL,
    revoked_by character varying(255),
    revoked_at timestamp with time zone,
    revoke_reason text
);


--
-- Name: sla_instance; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sla_instance (
    id character varying(64) NOT NULL,
    tenant_id character varying(64) NOT NULL,
    sla_key character varying(255) NOT NULL,
    scope_type character varying(64) NOT NULL,
    scope_id character varying(64) NOT NULL,
    state character varying(64) NOT NULL,
    calendar character varying(255),
    target_ms bigint NOT NULL,
    warn_ms bigint,
    started_at timestamp with time zone NOT NULL,
    due_at timestamp with time zone NOT NULL,
    warn_at timestamp with time zone,
    paused_at timestamp with time zone,
    paused_ms bigint NOT NULL,
    warned_flag smallint NOT NULL,
    breached_at timestamp with time zone,
    stopped_at timestamp with time zone,
    definition_key character varying(255)
);


--
-- Name: task_lifecycle; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.task_lifecycle (
    task_id character varying(64) NOT NULL,
    tenant_id character varying(64),
    claim_time timestamp with time zone,
    claimed_by character varying(255),
    in_progress_start timestamp with time zone,
    in_progress_by character varying(255),
    suspended_time timestamp with time zone,
    last_event character varying(64),
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: team_task_filter; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.team_task_filter (
    tenant_id character varying(64) NOT NULL,
    filter_id character varying(64) NOT NULL,
    name character varying(255) NOT NULL,
    owner_id character varying(255),
    query_json text NOT NULL,
    properties_json text,
    row_version integer NOT NULL,
    created_by character varying(255) NOT NULL,
    created_at timestamp with time zone NOT NULL
);


--
-- Name: telemetry_device; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.telemetry_device (
    tenant_id character varying(64) NOT NULL,
    device_id character varying(64) NOT NULL,
    asset_ref character varying(255),
    location_ref character varying(255),
    channel_key character varying(64),
    enabled smallint NOT NULL,
    last_seen_at timestamp with time zone,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);


--
-- Name: tenant_custom_field; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.tenant_custom_field (
    tenant_id character varying(64) NOT NULL,
    object_type character varying(255) NOT NULL,
    field_key character varying(80) NOT NULL,
    version integer NOT NULL,
    label character varying(255),
    required_flag smallint NOT NULL,
    read_only_flag smallint NOT NULL,
    schema_json text NOT NULL,
    effective_from date NOT NULL,
    effective_to date,
    created_by character varying(255) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    retired_by character varying(255),
    retired_at timestamp with time zone
);


--
-- Name: tombstone; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.tombstone (
    tenant_id character varying(64) NOT NULL,
    task_id character varying(64) NOT NULL,
    operation_id character varying(64),
    root_id character varying(64) NOT NULL,
    lock_version bigint NOT NULL,
    state character varying(64) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    lease_expires_at timestamp with time zone NOT NULL,
    expires_at timestamp with time zone NOT NULL
);


--
-- Name: unique_start; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.unique_start (
    tenant_id character varying(64) NOT NULL,
    definition_key character varying(255) NOT NULL,
    business_key character varying(255) NOT NULL,
    instance_id character varying(64),
    source character varying(64),
    message_id character varying(255),
    created_at timestamp with time zone NOT NULL
);


--
-- Name: work_step; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.work_step (
    operation_id character varying(64) NOT NULL,
    step_name character varying(255) NOT NULL,
    tenant_id character varying(64),
    work_id character varying(64) NOT NULL,
    step_seq integer NOT NULL,
    state character varying(64) NOT NULL,
    result_json text,
    provider_ref character varying(255),
    error text,
    attempt_id character varying(64) NOT NULL,
    lock_version bigint NOT NULL,
    created_at timestamp with time zone NOT NULL,
    recorded_at timestamp with time zone NOT NULL
);


--
-- Name: act_ge_bytearray act_ge_bytearray_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ge_bytearray
    ADD CONSTRAINT act_ge_bytearray_pkey PRIMARY KEY (id_);


--
-- Name: act_ge_property act_ge_property_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ge_property
    ADD CONSTRAINT act_ge_property_pkey PRIMARY KEY (name_);


--
-- Name: act_ge_schema_log act_ge_schema_log_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ge_schema_log
    ADD CONSTRAINT act_ge_schema_log_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_actinst act_hi_actinst_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_actinst
    ADD CONSTRAINT act_hi_actinst_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_attachment act_hi_attachment_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_attachment
    ADD CONSTRAINT act_hi_attachment_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_batch act_hi_batch_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_batch
    ADD CONSTRAINT act_hi_batch_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_caseactinst act_hi_caseactinst_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_caseactinst
    ADD CONSTRAINT act_hi_caseactinst_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_caseinst act_hi_caseinst_case_inst_id__key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_caseinst
    ADD CONSTRAINT act_hi_caseinst_case_inst_id__key UNIQUE (case_inst_id_);


--
-- Name: act_hi_caseinst act_hi_caseinst_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_caseinst
    ADD CONSTRAINT act_hi_caseinst_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_comment act_hi_comment_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_comment
    ADD CONSTRAINT act_hi_comment_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_dec_in act_hi_dec_in_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_dec_in
    ADD CONSTRAINT act_hi_dec_in_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_dec_out act_hi_dec_out_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_dec_out
    ADD CONSTRAINT act_hi_dec_out_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_decinst act_hi_decinst_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_decinst
    ADD CONSTRAINT act_hi_decinst_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_detail act_hi_detail_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_detail
    ADD CONSTRAINT act_hi_detail_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_ext_task_log act_hi_ext_task_log_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_ext_task_log
    ADD CONSTRAINT act_hi_ext_task_log_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_identitylink act_hi_identitylink_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_identitylink
    ADD CONSTRAINT act_hi_identitylink_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_incident act_hi_incident_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_incident
    ADD CONSTRAINT act_hi_incident_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_job_log act_hi_job_log_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_job_log
    ADD CONSTRAINT act_hi_job_log_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_op_log act_hi_op_log_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_op_log
    ADD CONSTRAINT act_hi_op_log_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_procinst act_hi_procinst_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_procinst
    ADD CONSTRAINT act_hi_procinst_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_procinst act_hi_procinst_proc_inst_id__key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_procinst
    ADD CONSTRAINT act_hi_procinst_proc_inst_id__key UNIQUE (proc_inst_id_);


--
-- Name: act_hi_taskinst act_hi_taskinst_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_taskinst
    ADD CONSTRAINT act_hi_taskinst_pkey PRIMARY KEY (id_);


--
-- Name: act_hi_varinst act_hi_varinst_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_hi_varinst
    ADD CONSTRAINT act_hi_varinst_pkey PRIMARY KEY (id_);


--
-- Name: act_id_group act_id_group_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_id_group
    ADD CONSTRAINT act_id_group_pkey PRIMARY KEY (id_);


--
-- Name: act_id_info act_id_info_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_id_info
    ADD CONSTRAINT act_id_info_pkey PRIMARY KEY (id_);


--
-- Name: act_id_membership act_id_membership_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_id_membership
    ADD CONSTRAINT act_id_membership_pkey PRIMARY KEY (user_id_, group_id_);


--
-- Name: act_id_tenant_member act_id_tenant_member_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_id_tenant_member
    ADD CONSTRAINT act_id_tenant_member_pkey PRIMARY KEY (id_);


--
-- Name: act_id_tenant act_id_tenant_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_id_tenant
    ADD CONSTRAINT act_id_tenant_pkey PRIMARY KEY (id_);


--
-- Name: act_id_user act_id_user_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_id_user
    ADD CONSTRAINT act_id_user_pkey PRIMARY KEY (id_);


--
-- Name: act_re_camformdef act_re_camformdef_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_re_camformdef
    ADD CONSTRAINT act_re_camformdef_pkey PRIMARY KEY (id_);


--
-- Name: act_re_case_def act_re_case_def_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_re_case_def
    ADD CONSTRAINT act_re_case_def_pkey PRIMARY KEY (id_);


--
-- Name: act_re_decision_def act_re_decision_def_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_re_decision_def
    ADD CONSTRAINT act_re_decision_def_pkey PRIMARY KEY (id_);


--
-- Name: act_re_decision_req_def act_re_decision_req_def_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_re_decision_req_def
    ADD CONSTRAINT act_re_decision_req_def_pkey PRIMARY KEY (id_);


--
-- Name: act_re_deployment act_re_deployment_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_re_deployment
    ADD CONSTRAINT act_re_deployment_pkey PRIMARY KEY (id_);


--
-- Name: act_re_procdef act_re_procdef_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_re_procdef
    ADD CONSTRAINT act_re_procdef_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_authorization act_ru_authorization_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_authorization
    ADD CONSTRAINT act_ru_authorization_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_batch act_ru_batch_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_batch
    ADD CONSTRAINT act_ru_batch_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_case_execution act_ru_case_execution_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_case_execution
    ADD CONSTRAINT act_ru_case_execution_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_case_sentry_part act_ru_case_sentry_part_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_case_sentry_part
    ADD CONSTRAINT act_ru_case_sentry_part_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_event_subscr act_ru_event_subscr_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_event_subscr
    ADD CONSTRAINT act_ru_event_subscr_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_execution act_ru_execution_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_execution
    ADD CONSTRAINT act_ru_execution_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_ext_task act_ru_ext_task_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_ext_task
    ADD CONSTRAINT act_ru_ext_task_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_filter act_ru_filter_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_filter
    ADD CONSTRAINT act_ru_filter_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_identitylink act_ru_identitylink_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_identitylink
    ADD CONSTRAINT act_ru_identitylink_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_incident act_ru_incident_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_incident
    ADD CONSTRAINT act_ru_incident_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_job act_ru_job_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_job
    ADD CONSTRAINT act_ru_job_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_jobdef act_ru_jobdef_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_jobdef
    ADD CONSTRAINT act_ru_jobdef_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_meter_log act_ru_meter_log_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_meter_log
    ADD CONSTRAINT act_ru_meter_log_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_task_meter_log act_ru_task_meter_log_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_task_meter_log
    ADD CONSTRAINT act_ru_task_meter_log_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_task act_ru_task_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_task
    ADD CONSTRAINT act_ru_task_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_variable act_ru_variable_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_variable
    ADD CONSTRAINT act_ru_variable_pkey PRIMARY KEY (id_);


--
-- Name: act_ru_authorization act_uniq_auth_group; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_authorization
    ADD CONSTRAINT act_uniq_auth_group UNIQUE (type_, group_id_, resource_type_, resource_id_);


--
-- Name: act_ru_authorization act_uniq_auth_user; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_authorization
    ADD CONSTRAINT act_uniq_auth_user UNIQUE (type_, user_id_, resource_type_, resource_id_);


--
-- Name: act_id_tenant_member act_uniq_tenant_memb_group; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_id_tenant_member
    ADD CONSTRAINT act_uniq_tenant_memb_group UNIQUE (tenant_id_, group_id_);


--
-- Name: act_id_tenant_member act_uniq_tenant_memb_user; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_id_tenant_member
    ADD CONSTRAINT act_uniq_tenant_memb_user UNIQUE (tenant_id_, user_id_);


--
-- Name: act_ru_variable act_uniq_variable; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_variable
    ADD CONSTRAINT act_uniq_variable UNIQUE (var_scope_, name_);


--
-- Name: databasechangeloglock databasechangeloglock_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.databasechangeloglock
    ADD CONSTRAINT databasechangeloglock_pkey PRIMARY KEY (id);


--
-- Name: onb_run onb_run_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.onb_run
    ADD CONSTRAINT onb_run_pkey PRIMARY KEY (run_id);


--
-- Name: ai_agent_approval pk_ai_agent_approval; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ai_agent_approval
    ADD CONSTRAINT pk_ai_agent_approval PRIMARY KEY (approval_id);


--
-- Name: ai_agent_run pk_ai_agent_run; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ai_agent_run
    ADD CONSTRAINT pk_ai_agent_run PRIMARY KEY (run_id);


--
-- Name: ai_agent_step pk_ai_agent_step; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ai_agent_step
    ADD CONSTRAINT pk_ai_agent_step PRIMARY KEY (run_id, step_no);


--
-- Name: ai_classification pk_ai_classification; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ai_classification
    ADD CONSTRAINT pk_ai_classification PRIMARY KEY (id);


--
-- Name: ai_draft pk_ai_draft; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ai_draft
    ADD CONSTRAINT pk_ai_draft PRIMARY KEY (draft_id);


--
-- Name: ai_kb_chunk pk_ai_kb_chunk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ai_kb_chunk
    ADD CONSTRAINT pk_ai_kb_chunk PRIMARY KEY (tenant_id, kb_key, version, id);


--
-- Name: ai_kb_version pk_ai_kb_version; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ai_kb_version
    ADD CONSTRAINT pk_ai_kb_version PRIMARY KEY (tenant_id, kb_key, version);


--
-- Name: ai_ocr_transcript pk_ai_ocr_transcript; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ai_ocr_transcript
    ADD CONSTRAINT pk_ai_ocr_transcript PRIMARY KEY (tenant_id, transcript_id);


--
-- Name: alarm_episode pk_alarm_episode; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.alarm_episode
    ADD CONSTRAINT pk_alarm_episode PRIMARY KEY (episode_id);


--
-- Name: api_contract pk_api_contract; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.api_contract
    ADD CONSTRAINT pk_api_contract PRIMARY KEY (tenant_id, package_id, contract_id, version);


--
-- Name: app_deployment pk_app_deployment; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.app_deployment
    ADD CONSTRAINT pk_app_deployment PRIMARY KEY (id);


--
-- Name: attachment pk_attachment; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.attachment
    ADD CONSTRAINT pk_attachment PRIMARY KEY (attachment_id);


--
-- Name: audit_checkpoint pk_audit_checkpoint; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.audit_checkpoint
    ADD CONSTRAINT pk_audit_checkpoint PRIMARY KEY (tenant_id, chain_id, up_to_seq);


--
-- Name: audit_event pk_audit_event; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.audit_event
    ADD CONSTRAINT pk_audit_event PRIMARY KEY (tenant_id, chain_id, seq);


--
-- Name: audit_merkle_checkpoint pk_audit_merkle_checkpoint; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.audit_merkle_checkpoint
    ADD CONSTRAINT pk_audit_merkle_checkpoint PRIMARY KEY (tenant_id, checkpoint_no);


--
-- Name: audit_payload pk_audit_payload; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.audit_payload
    ADD CONSTRAINT pk_audit_payload PRIMARY KEY (event_id);


--
-- Name: audit_pending pk_audit_pending; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.audit_pending
    ADD CONSTRAINT pk_audit_pending PRIMARY KEY (pending_id);


--
-- Name: auth_condition pk_auth_condition; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_condition
    ADD CONSTRAINT pk_auth_condition PRIMARY KEY (tenant_id, condition_id);


--
-- Name: auth_effective pk_auth_effective; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_effective
    ADD CONSTRAINT pk_auth_effective PRIMARY KEY (tenant_id, principal_id, resource_type, resource_id, deny_flag, cond_key);


--
-- Name: auth_grant_source pk_auth_grant_source; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_grant_source
    ADD CONSTRAINT pk_auth_grant_source PRIMARY KEY (tenant_id, principal_id, resource_type, resource_id, deny_flag, cond_key, source_key);


--
-- Name: auth_membership pk_auth_membership; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_membership
    ADD CONSTRAINT pk_auth_membership PRIMARY KEY (tenant_id, member_id, principal_id, source_id);


--
-- Name: auth_policy_version pk_auth_policy_version; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_policy_version
    ADD CONSTRAINT pk_auth_policy_version PRIMARY KEY (tenant_id);


--
-- Name: bil_document pk_bil_document; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bil_document
    ADD CONSTRAINT pk_bil_document PRIMARY KEY (tenant_id, doc_type, doc_key);


--
-- Name: bill_unverified_accrual_pause pk_bill_unverified_accrual_pau; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bill_unverified_accrual_pause
    ADD CONSTRAINT pk_bill_unverified_accrual_pau PRIMARY KEY (tenant_id, payment_id, base_account_id, as_of);


--
-- Name: bill_unverified_payment pk_bill_unverified_payment; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bill_unverified_payment
    ADD CONSTRAINT pk_bill_unverified_payment PRIMARY KEY (tenant_id, payment_id);


--
-- Name: cf_action_item pk_cf_action_item; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_action_item
    ADD CONSTRAINT pk_cf_action_item PRIMARY KEY (tenant_id, action_id);


--
-- Name: cf_agenda_item pk_cf_agenda_item; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_agenda_item
    ADD CONSTRAINT pk_cf_agenda_item PRIMARY KEY (tenant_id, item_id);


--
-- Name: cf_attendance pk_cf_attendance; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_attendance
    ADD CONSTRAINT pk_cf_attendance PRIMARY KEY (tenant_id, meeting_id, attendee_ref);


--
-- Name: cf_case pk_cf_case; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_case
    ADD CONSTRAINT pk_cf_case PRIMARY KEY (tenant_id, case_id);


--
-- Name: cf_case_link pk_cf_case_link; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_case_link
    ADD CONSTRAINT pk_cf_case_link PRIMARY KEY (tenant_id, link_id);


--
-- Name: cf_case_party pk_cf_case_party; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_case_party
    ADD CONSTRAINT pk_cf_case_party PRIMARY KEY (tenant_id, case_party_id);


--
-- Name: cf_case_record pk_cf_case_record; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_case_record
    ADD CONSTRAINT pk_cf_case_record PRIMARY KEY (tenant_id, record_id);


--
-- Name: cf_committee pk_cf_committee; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_committee
    ADD CONSTRAINT pk_cf_committee PRIMARY KEY (tenant_id, committee_id);


--
-- Name: cf_committee_member pk_cf_committee_member; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_committee_member
    ADD CONSTRAINT pk_cf_committee_member PRIMARY KEY (tenant_id, member_id);


--
-- Name: cf_config pk_cf_config; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_config
    ADD CONSTRAINT pk_cf_config PRIMARY KEY (tenant_id, config_kind, config_key, version);


--
-- Name: cf_deadline pk_cf_deadline; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_deadline
    ADD CONSTRAINT pk_cf_deadline PRIMARY KEY (tenant_id, deadline_id);


--
-- Name: cf_decision pk_cf_decision; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_decision
    ADD CONSTRAINT pk_cf_decision PRIMARY KEY (tenant_id, decision_id);


--
-- Name: cf_document pk_cf_document; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_document
    ADD CONSTRAINT pk_cf_document PRIMARY KEY (tenant_id, document_id);


--
-- Name: cf_event pk_cf_event; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_event
    ADD CONSTRAINT pk_cf_event PRIMARY KEY (tenant_id, event_id);


--
-- Name: cf_folder pk_cf_folder; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_folder
    ADD CONSTRAINT pk_cf_folder PRIMARY KEY (tenant_id, folder_id);


--
-- Name: cf_hearing pk_cf_hearing; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_hearing
    ADD CONSTRAINT pk_cf_hearing PRIMARY KEY (tenant_id, hearing_id);


--
-- Name: cf_meeting pk_cf_meeting; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_meeting
    ADD CONSTRAINT pk_cf_meeting PRIMARY KEY (tenant_id, meeting_id);


--
-- Name: cf_minutes pk_cf_minutes; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_minutes
    ADD CONSTRAINT pk_cf_minutes PRIMARY KEY (tenant_id, meeting_id, version);


--
-- Name: cf_note pk_cf_note; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_note
    ADD CONSTRAINT pk_cf_note PRIMARY KEY (tenant_id, note_id);


--
-- Name: cf_notice pk_cf_notice; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_notice
    ADD CONSTRAINT pk_cf_notice PRIMARY KEY (tenant_id, notice_id);


--
-- Name: cf_number_seq pk_cf_number_seq; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_number_seq
    ADD CONSTRAINT pk_cf_number_seq PRIMARY KEY (tenant_id, series_key, period_key);


--
-- Name: cf_party pk_cf_party; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_party
    ADD CONSTRAINT pk_cf_party PRIMARY KEY (tenant_id, party_id);


--
-- Name: cf_party_key pk_cf_party_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_party_key
    ADD CONSTRAINT pk_cf_party_key PRIMARY KEY (tenant_id, key_hash, party_id);


--
-- Name: cf_reference pk_cf_reference; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_reference
    ADD CONSTRAINT pk_cf_reference PRIMARY KEY (tenant_id, reference_id);


--
-- Name: cf_reference_move pk_cf_reference_move; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cf_reference_move
    ADD CONSTRAINT pk_cf_reference_move PRIMARY KEY (tenant_id, move_id);


--
-- Name: cfg_case_binding pk_cfg_case_binding; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cfg_case_binding
    ADD CONSTRAINT pk_cfg_case_binding PRIMARY KEY (tenant_id, root_id);


--
-- Name: cfg_change pk_cfg_change; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cfg_change
    ADD CONSTRAINT pk_cfg_change PRIMARY KEY (change_id);


--
-- Name: cfg_master_code pk_cfg_master_code; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cfg_master_code
    ADD CONSTRAINT pk_cfg_master_code PRIMARY KEY (scope_id, scheme_id, segment_id, parent_code, code, valid_from);


--
-- Name: cfg_profile pk_cfg_profile; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cfg_profile
    ADD CONSTRAINT pk_cfg_profile PRIMARY KEY (profile_id, version);


--
-- Name: cfg_series pk_cfg_series; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cfg_series
    ADD CONSTRAINT pk_cfg_series PRIMARY KEY (scope_id, series_id, unit_id, period);


--
-- Name: cfg_series_reservation pk_cfg_series_reservation; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cfg_series_reservation
    ADD CONSTRAINT pk_cfg_series_reservation PRIMARY KEY (scope_id, series_id, res_key);


--
-- Name: ch_conversation pk_ch_conversation; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ch_conversation
    ADD CONSTRAINT pk_ch_conversation PRIMARY KEY (id);


--
-- Name: ch_inbound_seen pk_ch_inbound_seen; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ch_inbound_seen
    ADD CONSTRAINT pk_ch_inbound_seen PRIMARY KEY (tenant_id, channel, message_id);


--
-- Name: ch_message pk_ch_message; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ch_message
    ADD CONSTRAINT pk_ch_message PRIMARY KEY (id);


--
-- Name: ch_message_gram pk_ch_message_gram; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ch_message_gram
    ADD CONSTRAINT pk_ch_message_gram PRIMARY KEY (message_id, gram);


--
-- Name: ch_opt_in pk_ch_opt_in; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ch_opt_in
    ADD CONSTRAINT pk_ch_opt_in PRIMARY KEY (tenant_id, channel, external_id);


--
-- Name: ch_participant pk_ch_participant; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ch_participant
    ADD CONSTRAINT pk_ch_participant PRIMARY KEY (conversation_id, principal_id);


--
-- Name: ch_poll_cursor pk_ch_poll_cursor; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ch_poll_cursor
    ADD CONSTRAINT pk_ch_poll_cursor PRIMARY KEY (tenant_id, channel);


--
-- Name: cmp_audit_evidence pk_cmp_audit_evidence; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_audit_evidence
    ADD CONSTRAINT pk_cmp_audit_evidence PRIMARY KEY (tenant_id, audit_id);


--
-- Name: cmp_breach pk_cmp_breach; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_breach
    ADD CONSTRAINT pk_cmp_breach PRIMARY KEY (tenant_id, breach_id);


--
-- Name: cmp_breach_notice pk_cmp_breach_notice; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_breach_notice
    ADD CONSTRAINT pk_cmp_breach_notice PRIMARY KEY (tenant_id, breach_id, principal_ref);


--
-- Name: cmp_breach_plan pk_cmp_breach_plan; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_breach_plan
    ADD CONSTRAINT pk_cmp_breach_plan PRIMARY KEY (tenant_id, breach_id, rule_code);


--
-- Name: cmp_breach_root pk_cmp_breach_root; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_breach_root
    ADD CONSTRAINT pk_cmp_breach_root PRIMARY KEY (tenant_id, breach_id, root_id);


--
-- Name: cmp_consent pk_cmp_consent; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_consent
    ADD CONSTRAINT pk_cmp_consent PRIMARY KEY (tenant_id, consent_id);


--
-- Name: cmp_consent_purpose pk_cmp_consent_purpose; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_consent_purpose
    ADD CONSTRAINT pk_cmp_consent_purpose PRIMARY KEY (tenant_id, consent_id, purpose_code);


--
-- Name: cmp_contact pk_cmp_contact; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_contact
    ADD CONSTRAINT pk_cmp_contact PRIMARY KEY (tenant_id, contact_id);


--
-- Name: cmp_disclosure pk_cmp_disclosure; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_disclosure
    ADD CONSTRAINT pk_cmp_disclosure PRIMARY KEY (tenant_id, disclosure_id);


--
-- Name: cmp_guardian_verification pk_cmp_guardian_verification; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_guardian_verification
    ADD CONSTRAINT pk_cmp_guardian_verification PRIMARY KEY (tenant_id, verification_id);


--
-- Name: cmp_impact_assessment pk_cmp_impact_assessment; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_impact_assessment
    ADD CONSTRAINT pk_cmp_impact_assessment PRIMARY KEY (tenant_id, assessment_id);


--
-- Name: cmp_incident pk_cmp_incident; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_incident
    ADD CONSTRAINT pk_cmp_incident PRIMARY KEY (tenant_id, incident_id);


--
-- Name: cmp_lawful_request pk_cmp_lawful_request; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_lawful_request
    ADD CONSTRAINT pk_cmp_lawful_request PRIMARY KEY (tenant_id, request_id);


--
-- Name: cmp_log_segment pk_cmp_log_segment; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_log_segment
    ADD CONSTRAINT pk_cmp_log_segment PRIMARY KEY (tenant_id, segment_id);


--
-- Name: cmp_log_source pk_cmp_log_source; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_log_source
    ADD CONSTRAINT pk_cmp_log_source PRIMARY KEY (tenant_id, source_id);


--
-- Name: cmp_national_id_vault pk_cmp_national_id_vault; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_national_id_vault
    ADD CONSTRAINT pk_cmp_national_id_vault PRIMARY KEY (tenant_id, reference_key);


--
-- Name: cmp_nomination pk_cmp_nomination; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_nomination
    ADD CONSTRAINT pk_cmp_nomination PRIMARY KEY (tenant_id, nomination_id);


--
-- Name: cmp_notice pk_cmp_notice; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_notice
    ADD CONSTRAINT pk_cmp_notice PRIMARY KEY (tenant_id, notice_key, version, language);


--
-- Name: cmp_notice_delivery pk_cmp_notice_delivery; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_notice_delivery
    ADD CONSTRAINT pk_cmp_notice_delivery PRIMARY KEY (tenant_id, delivery_id);


--
-- Name: cmp_ntp_check pk_cmp_ntp_check; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_ntp_check
    ADD CONSTRAINT pk_cmp_ntp_check PRIMARY KEY (tenant_id, check_id);


--
-- Name: cmp_objection pk_cmp_objection; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_objection
    ADD CONSTRAINT pk_cmp_objection PRIMARY KEY (tenant_id, principal_ref, purpose_code);


--
-- Name: cmp_otp_challenge pk_cmp_otp_challenge; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_otp_challenge
    ADD CONSTRAINT pk_cmp_otp_challenge PRIMARY KEY (tenant_id, challenge_id);


--
-- Name: cmp_processing_activity pk_cmp_processing_activity; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_processing_activity
    ADD CONSTRAINT pk_cmp_processing_activity PRIMARY KEY (tenant_id, activity_id);


--
-- Name: cmp_purpose pk_cmp_purpose; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_purpose
    ADD CONSTRAINT pk_cmp_purpose PRIMARY KEY (tenant_id, purpose_code);


--
-- Name: cmp_report pk_cmp_report; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_report
    ADD CONSTRAINT pk_cmp_report PRIMARY KEY (tenant_id, report_id);


--
-- Name: cmp_restriction pk_cmp_restriction; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_restriction
    ADD CONSTRAINT pk_cmp_restriction PRIMARY KEY (tenant_id, restriction_id);


--
-- Name: cmp_retention_item pk_cmp_retention_item; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_retention_item
    ADD CONSTRAINT pk_cmp_retention_item PRIMARY KEY (tenant_id, item_id);


--
-- Name: cmp_rights_request pk_cmp_rights_request; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_rights_request
    ADD CONSTRAINT pk_cmp_rights_request PRIMARY KEY (tenant_id, request_id);


--
-- Name: cmp_tier_status pk_cmp_tier_status; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_tier_status
    ADD CONSTRAINT pk_cmp_tier_status PRIMARY KEY (tenant_id);


--
-- Name: cmp_transfer_decision pk_cmp_transfer_decision; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cmp_transfer_decision
    ADD CONSTRAINT pk_cmp_transfer_decision PRIMARY KEY (tenant_id, decision_id);


--
-- Name: connector_call pk_connector_call; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.connector_call
    ADD CONSTRAINT pk_connector_call PRIMARY KEY (operation_id);


--
-- Name: content_item pk_content_item; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.content_item
    ADD CONSTRAINT pk_content_item PRIMARY KEY (id);


--
-- Name: content_version pk_content_version; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.content_version
    ADD CONSTRAINT pk_content_version PRIMARY KEY (item_id, version);


--
-- Name: debug_breakpoint pk_debug_breakpoint; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.debug_breakpoint
    ADD CONSTRAINT pk_debug_breakpoint PRIMARY KEY (tenant_id, definition_key, activity_id);


--
-- Name: dlt_registration pk_dlt_registration; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.dlt_registration
    ADD CONSTRAINT pk_dlt_registration PRIMARY KEY (tenant_id);


--
-- Name: dlt_registration_item pk_dlt_registration_item; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.dlt_registration_item
    ADD CONSTRAINT pk_dlt_registration_item PRIMARY KEY (tenant_id, kind, item_key);


--
-- Name: dyn_injection pk_dyn_injection; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.dyn_injection
    ADD CONSTRAINT pk_dyn_injection PRIMARY KEY (id);


--
-- Name: env_binding pk_env_binding; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.env_binding
    ADD CONSTRAINT pk_env_binding PRIMARY KEY (tenant_id, env, name, version);


--
-- Name: evt_channel_def pk_evt_channel_def; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evt_channel_def
    ADD CONSTRAINT pk_evt_channel_def PRIMARY KEY (tenant_id, channel_key, version);


--
-- Name: evt_definition_seq pk_evt_definition_seq; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evt_definition_seq
    ADD CONSTRAINT pk_evt_definition_seq PRIMARY KEY (tenant_id, def_kind, def_key);


--
-- Name: evt_event_def pk_evt_event_def; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evt_event_def
    ADD CONSTRAINT pk_evt_event_def PRIMARY KEY (tenant_id, event_key, version);


--
-- Name: evt_log pk_evt_log; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evt_log
    ADD CONSTRAINT pk_evt_log PRIMARY KEY (id);


--
-- Name: exclusive_lease pk_exclusive_lease; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.exclusive_lease
    ADD CONSTRAINT pk_exclusive_lease PRIMARY KEY (tenant_id, scope_key);


--
-- Name: exec_job_slot pk_exec_job_slot; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.exec_job_slot
    ADD CONSTRAINT pk_exec_job_slot PRIMARY KEY (job_id);


--
-- Name: exec_map pk_exec_map; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.exec_map
    ADD CONSTRAINT pk_exec_map PRIMARY KEY (cluster_id);


--
-- Name: exec_node pk_exec_node; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.exec_node
    ADD CONSTRAINT pk_exec_node PRIMARY KEY (node_id);


--
-- Name: exec_partition pk_exec_partition; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.exec_partition
    ADD CONSTRAINT pk_exec_partition PRIMARY KEY (partition_id);


--
-- Name: exec_resize pk_exec_resize; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.exec_resize
    ADD CONSTRAINT pk_exec_resize PRIMARY KEY (resize_id);


--
-- Name: exec_slot pk_exec_slot; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.exec_slot
    ADD CONSTRAINT pk_exec_slot PRIMARY KEY (slot);


--
-- Name: fld_assignment pk_fld_assignment; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_assignment
    ADD CONSTRAINT pk_fld_assignment PRIMARY KEY (tenant_id, assignment_id);


--
-- Name: fld_change pk_fld_change; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_change
    ADD CONSTRAINT pk_fld_change PRIMARY KEY (tenant_id, change_seq);


--
-- Name: fld_conflict pk_fld_conflict; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_conflict
    ADD CONSTRAINT pk_fld_conflict PRIMARY KEY (tenant_id, conflict_id);


--
-- Name: fld_device pk_fld_device; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_device
    ADD CONSTRAINT pk_fld_device PRIMARY KEY (tenant_id, device_id);


--
-- Name: fld_evidence pk_fld_evidence; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_evidence
    ADD CONSTRAINT pk_fld_evidence PRIMARY KEY (tenant_id, evidence_id);


--
-- Name: fld_finding pk_fld_finding; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_finding
    ADD CONSTRAINT pk_fld_finding PRIMARY KEY (tenant_id, finding_id);


--
-- Name: fld_job pk_fld_job; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_job
    ADD CONSTRAINT pk_fld_job PRIMARY KEY (tenant_id, job_id);


--
-- Name: fld_offer pk_fld_offer; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_offer
    ADD CONSTRAINT pk_fld_offer PRIMARY KEY (tenant_id, offer_id);


--
-- Name: fld_packet pk_fld_packet; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_packet
    ADD CONSTRAINT pk_fld_packet PRIMARY KEY (tenant_id, packet_id);


--
-- Name: fld_position pk_fld_position; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_position
    ADD CONSTRAINT pk_fld_position PRIMARY KEY (tenant_id, unit_id, fix_at);


--
-- Name: fld_schedule pk_fld_schedule; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_schedule
    ADD CONSTRAINT pk_fld_schedule PRIMARY KEY (tenant_id, schedule_id);


--
-- Name: fld_selection pk_fld_selection; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_selection
    ADD CONSTRAINT pk_fld_selection PRIMARY KEY (tenant_id, selection_id);


--
-- Name: fld_seq pk_fld_seq; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_seq
    ADD CONSTRAINT pk_fld_seq PRIMARY KEY (tenant_id, seq_name);


--
-- Name: fld_sync_op pk_fld_sync_op; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_sync_op
    ADD CONSTRAINT pk_fld_sync_op PRIMARY KEY (tenant_id, operation_id);


--
-- Name: fld_template pk_fld_template; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_template
    ADD CONSTRAINT pk_fld_template PRIMARY KEY (tenant_id, template_key, version);


--
-- Name: fld_trip pk_fld_trip; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_trip
    ADD CONSTRAINT pk_fld_trip PRIMARY KEY (tenant_id, trip_id);


--
-- Name: fld_unit pk_fld_unit; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fld_unit
    ADD CONSTRAINT pk_fld_unit PRIMARY KEY (tenant_id, unit_id);


--
-- Name: form_def pk_form_def; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.form_def
    ADD CONSTRAINT pk_form_def PRIMARY KEY (tenant_id, form_key, version);


--
-- Name: form_draft pk_form_draft; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.form_draft
    ADD CONSTRAINT pk_form_draft PRIMARY KEY (draft_id);


--
-- Name: form_submission pk_form_submission; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.form_submission
    ADD CONSTRAINT pk_form_submission PRIMARY KEY (submission_id);


--
-- Name: geo_external_layer pk_geo_external_layer; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.geo_external_layer
    ADD CONSTRAINT pk_geo_external_layer PRIMARY KEY (tenant_id, layer_ref);


--
-- Name: geo_feature pk_geo_feature; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.geo_feature
    ADD CONSTRAINT pk_geo_feature PRIMARY KEY (tenant_id, feature_id);


--
-- Name: geo_feature_cell pk_geo_feature_cell; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.geo_feature_cell
    ADD CONSTRAINT pk_geo_feature_cell PRIMARY KEY (tenant_id, layer_code, cell, feature_id);


--
-- Name: geo_fence pk_geo_fence; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.geo_fence
    ADD CONSTRAINT pk_geo_fence PRIMARY KEY (tenant_id, fence_id);


--
-- Name: geo_layer pk_geo_layer; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.geo_layer
    ADD CONSTRAINT pk_geo_layer PRIMARY KEY (tenant_id, layer_code);


--
-- Name: geo_object_geometry pk_geo_object_geometry; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.geo_object_geometry
    ADD CONSTRAINT pk_geo_object_geometry PRIMARY KEY (tenant_id, object_type, object_id, attribute);


--
-- Name: grant_assignment pk_grant_assignment; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.grant_assignment
    ADD CONSTRAINT pk_grant_assignment PRIMARY KEY (tenant_id, assignment_id);


--
-- Name: grant_role pk_grant_role; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.grant_role
    ADD CONSTRAINT pk_grant_role PRIMARY KEY (tenant_id, role_key);


--
-- Name: hrm_activity_instance pk_hrm_activity_instance; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hrm_activity_instance
    ADD CONSTRAINT pk_hrm_activity_instance PRIMARY KEY (id);


--
-- Name: hrm_checkpoint pk_hrm_checkpoint; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hrm_checkpoint
    ADD CONSTRAINT pk_hrm_checkpoint PRIMARY KEY (projector, tenant_id, root_id);


--
-- Name: hrm_process_instance pk_hrm_process_instance; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hrm_process_instance
    ADD CONSTRAINT pk_hrm_process_instance PRIMARY KEY (id);


--
-- Name: hrm_task pk_hrm_task; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hrm_task
    ADD CONSTRAINT pk_hrm_task PRIMARY KEY (id);


--
-- Name: idempotency_record pk_idempotency_record; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.idempotency_record
    ADD CONSTRAINT pk_idempotency_record PRIMARY KEY (tenant_id, command_type, idem_key);


--
-- Name: inbox pk_inbox; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.inbox
    ADD CONSTRAINT pk_inbox PRIMARY KEY (tenant_id, source, message_id);


--
-- Name: instance_business_status pk_instance_business_status; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.instance_business_status
    ADD CONSTRAINT pk_instance_business_status PRIMARY KEY (instance_id);


--
-- Name: instance_link pk_instance_link; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.instance_link
    ADD CONSTRAINT pk_instance_link PRIMARY KEY (id);


--
-- Name: integration_dead_letter pk_integration_dead_letter; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.integration_dead_letter
    ADD CONSTRAINT pk_integration_dead_letter PRIMARY KEY (id);


--
-- Name: integration_dsc_certificate pk_integration_dsc_certificate; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.integration_dsc_certificate
    ADD CONSTRAINT pk_integration_dsc_certificate PRIMARY KEY (tenant_id, certificate_sha256);


--
-- Name: integration_dsc_prepared pk_integration_dsc_prepared; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.integration_dsc_prepared
    ADD CONSTRAINT pk_integration_dsc_prepared PRIMARY KEY (tenant_id, prepare_id);


--
-- Name: integration_leader pk_integration_leader; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.integration_leader
    ADD CONSTRAINT pk_integration_leader PRIMARY KEY (name);


--
-- Name: integration_webhook_state pk_integration_webhook_state; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.integration_webhook_state
    ADD CONSTRAINT pk_integration_webhook_state PRIMARY KEY (destination);


--
-- Name: job_acquire_lock pk_job_acquire_lock; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.job_acquire_lock
    ADD CONSTRAINT pk_job_acquire_lock PRIMARY KEY (lock_name);


--
-- Name: job_trace_context pk_job_trace_context; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.job_trace_context
    ADD CONSTRAINT pk_job_trace_context PRIMARY KEY (job_id);


--
-- Name: ldg_accounting pk_ldg_accounting; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ldg_accounting
    ADD CONSTRAINT pk_ldg_accounting PRIMARY KEY (entry_id);


--
-- Name: ldg_balance pk_ldg_balance; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ldg_balance
    ADD CONSTRAINT pk_ldg_balance PRIMARY KEY (account_id);


--
-- Name: ldg_entry pk_ldg_entry; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ldg_entry
    ADD CONSTRAINT pk_ldg_entry PRIMARY KEY (tenant_id, reference);


--
-- Name: ldg_freeze pk_ldg_freeze; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ldg_freeze
    ADD CONSTRAINT pk_ldg_freeze PRIMARY KEY (tenant_id, order_id);


--
-- Name: ldg_hold pk_ldg_hold; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ldg_hold
    ADD CONSTRAINT pk_ldg_hold PRIMARY KEY (tenant_id, reference);


--
-- Name: legal_hold pk_legal_hold; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.legal_hold
    ADD CONSTRAINT pk_legal_hold PRIMARY KEY (tenant_id, root_id, hold_id);


--
-- Name: mi_aggregate pk_mi_aggregate; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mi_aggregate
    ADD CONSTRAINT pk_mi_aggregate PRIMARY KEY (process_instance_id, mi_body_instance_id, loop_counter);


--
-- Name: mod_action pk_mod_action; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mod_action
    ADD CONSTRAINT pk_mod_action PRIMARY KEY (tenant_id, action_key, version);


--
-- Name: mod_action_run pk_mod_action_run; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mod_action_run
    ADD CONSTRAINT pk_mod_action_run PRIMARY KEY (operation_id);


--
-- Name: mod_edit_lease pk_mod_edit_lease; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mod_edit_lease
    ADD CONSTRAINT pk_mod_edit_lease PRIMARY KEY (tenant_id, file_id);


--
-- Name: mod_service_mock pk_mod_service_mock; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mod_service_mock
    ADD CONSTRAINT pk_mod_service_mock PRIMARY KEY (tenant_id, service, operation);


--
-- Name: mod_takeover_draft pk_mod_takeover_draft; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mod_takeover_draft
    ADD CONSTRAINT pk_mod_takeover_draft PRIMARY KEY (id);


--
-- Name: mod_template pk_mod_template; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mod_template
    ADD CONSTRAINT pk_mod_template PRIMARY KEY (tenant_id, template_id, version);


--
-- Name: mod_test_run pk_mod_test_run; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.mod_test_run
    ADD CONSTRAINT pk_mod_test_run PRIMARY KEY (run_id);


--
-- Name: notification_delivery pk_notification_delivery; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notification_delivery
    ADD CONSTRAINT pk_notification_delivery PRIMARY KEY (tenant_id, operation_id);


--
-- Name: notification_delivery_report pk_notification_delivery_repor; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notification_delivery_report
    ADD CONSTRAINT pk_notification_delivery_repor PRIMARY KEY (tenant_id, report_id);


--
-- Name: operation_ledger pk_operation_ledger; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.operation_ledger
    ADD CONSTRAINT pk_operation_ledger PRIMARY KEY (operation_id);


--
-- Name: ops_bulk_chunk pk_ops_bulk_chunk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_bulk_chunk
    ADD CONSTRAINT pk_ops_bulk_chunk PRIMARY KEY (job_id, chunk_seq);


--
-- Name: ops_bulk_job pk_ops_bulk_job; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_bulk_job
    ADD CONSTRAINT pk_ops_bulk_job PRIMARY KEY (id);


--
-- Name: ops_bulk_key pk_ops_bulk_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_bulk_key
    ADD CONSTRAINT pk_ops_bulk_key PRIMARY KEY (tenant_id, object_type, external_id);


--
-- Name: ops_bulk_row pk_ops_bulk_row; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_bulk_row
    ADD CONSTRAINT pk_ops_bulk_row PRIMARY KEY (job_id, chunk_seq, row_seq);


--
-- Name: ops_fmig_ack pk_ops_fmig_ack; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_fmig_ack
    ADD CONSTRAINT pk_ops_fmig_ack PRIMARY KEY (tenant_id, source_system, definition_id);


--
-- Name: ops_fmig_item pk_ops_fmig_item; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_fmig_item
    ADD CONSTRAINT pk_ops_fmig_item PRIMARY KEY (run_id, source_instance_id);


--
-- Name: ops_fmig_run pk_ops_fmig_run; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_fmig_run
    ADD CONSTRAINT pk_ops_fmig_run PRIMARY KEY (run_id);


--
-- Name: ops_index_job pk_ops_index_job; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_index_job
    ADD CONSTRAINT pk_ops_index_job PRIMARY KEY (generation);


--
-- Name: ops_mig_checkpoint pk_ops_mig_checkpoint; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_mig_checkpoint
    ADD CONSTRAINT pk_ops_mig_checkpoint PRIMARY KEY (job_id, source_table);


--
-- Name: ops_mig_row pk_ops_mig_row; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_mig_row
    ADD CONSTRAINT pk_ops_mig_row PRIMARY KEY (job_id, source_table, source_id);


--
-- Name: ops_retention_run pk_ops_retention_run; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_retention_run
    ADD CONSTRAINT pk_ops_retention_run PRIMARY KEY (run_id);


--
-- Name: ops_search_alias pk_ops_search_alias; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_search_alias
    ADD CONSTRAINT pk_ops_search_alias PRIMARY KEY (tenant_id);


--
-- Name: ops_search_doc pk_ops_search_doc; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_search_doc
    ADD CONSTRAINT pk_ops_search_doc PRIMARY KEY (generation, tenant_id, doc_type, id);


--
-- Name: ops_secret pk_ops_secret; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_secret
    ADD CONSTRAINT pk_ops_secret PRIMARY KEY (tenant_id, ref_name);


--
-- Name: ops_usage_daily pk_ops_usage_daily; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_usage_daily
    ADD CONSTRAINT pk_ops_usage_daily PRIMARY KEY (tenant_id, day_utc, metric);


--
-- Name: ops_utc_cell pk_ops_utc_cell; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_utc_cell
    ADD CONSTRAINT pk_ops_utc_cell PRIMARY KEY (table_name, column_name, key_hash);


--
-- Name: ops_utc_gate pk_ops_utc_gate; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_utc_gate
    ADD CONSTRAINT pk_ops_utc_gate PRIMARY KEY (gate_id);


--
-- Name: ops_utc_run pk_ops_utc_run; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_utc_run
    ADD CONSTRAINT pk_ops_utc_run PRIMARY KEY (run_id);


--
-- Name: ops_variable pk_ops_variable; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ops_variable
    ADD CONSTRAINT pk_ops_variable PRIMARY KEY (scope_id, name);


--
-- Name: outbox pk_outbox; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.outbox
    ADD CONSTRAINT pk_outbox PRIMARY KEY (id);


--
-- Name: outbox_delivery pk_outbox_delivery; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.outbox_delivery
    ADD CONSTRAINT pk_outbox_delivery PRIMARY KEY (outbox_id, destination);


--
-- Name: pack_batch_item pk_pack_batch_item; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pack_batch_item
    ADD CONSTRAINT pk_pack_batch_item PRIMARY KEY (tenant_id, batch_id, batch_round, item_key);


--
-- Name: pack_definition pk_pack_definition; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pack_definition
    ADD CONSTRAINT pk_pack_definition PRIMARY KEY (pack_key, version);


--
-- Name: pack_ledger_account pk_pack_ledger_account; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pack_ledger_account
    ADD CONSTRAINT pk_pack_ledger_account PRIMARY KEY (tenant_id, ledger, account);


--
-- Name: pack_ledger_posting pk_pack_ledger_posting; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pack_ledger_posting
    ADD CONSTRAINT pk_pack_ledger_posting PRIMARY KEY (tenant_id, ledger, account, reference);


--
-- Name: pack_operation pk_pack_operation; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pack_operation
    ADD CONSTRAINT pk_pack_operation PRIMARY KEY (tenant_id, operation_id);


--
-- Name: pack_tenant_config pk_pack_tenant_config; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pack_tenant_config
    ADD CONSTRAINT pk_pack_tenant_config PRIMARY KEY (tenant_id, pack_key, config_key);


--
-- Name: package_signature pk_package_signature; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.package_signature
    ADD CONSTRAINT pk_package_signature PRIMARY KEY (tenant_id, package_hash, signer_role);


--
-- Name: package_version pk_package_version; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.package_version
    ADD CONSTRAINT pk_package_version PRIMARY KEY (tenant_id, package_key, version);


--
-- Name: pg_achievement pk_pg_achievement; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pg_achievement
    ADD CONSTRAINT pk_pg_achievement PRIMARY KEY (tenant_id, programme_id, indicator_key, period_id, org_unit);


--
-- Name: pg_alert pk_pg_alert; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pg_alert
    ADD CONSTRAINT pk_pg_alert PRIMARY KEY (tenant_id, alert_id);


--
-- Name: pg_programme_config pk_pg_config; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pg_programme_config
    ADD CONSTRAINT pk_pg_config PRIMARY KEY (tenant_id, version);


--
-- Name: pg_dashboard_snapshot pk_pg_dashboard_snapshot; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pg_dashboard_snapshot
    ADD CONSTRAINT pk_pg_dashboard_snapshot PRIMARY KEY (tenant_id, programme_id, period_id, org_unit);


--
-- Name: pg_financial pk_pg_financial; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pg_financial
    ADD CONSTRAINT pk_pg_financial PRIMARY KEY (tenant_id, programme_id, period_id, org_unit, head);


--
-- Name: pg_indicator pk_pg_indicator; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pg_indicator
    ADD CONSTRAINT pk_pg_indicator PRIMARY KEY (tenant_id, indicator_key, version);


--
-- Name: pg_milestone pk_pg_milestone; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pg_milestone
    ADD CONSTRAINT pk_pg_milestone PRIMARY KEY (tenant_id, milestone_id);


--
-- Name: pg_period pk_pg_period; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pg_period
    ADD CONSTRAINT pk_pg_period PRIMARY KEY (tenant_id, period_id);


--
-- Name: pg_programme pk_pg_programme; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pg_programme
    ADD CONSTRAINT pk_pg_programme PRIMARY KEY (tenant_id, programme_id);


--
-- Name: pg_return pk_pg_return; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pg_return
    ADD CONSTRAINT pk_pg_return PRIMARY KEY (tenant_id, return_id);


--
-- Name: pg_return_def pk_pg_return_def; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pg_return_def
    ADD CONSTRAINT pk_pg_return_def PRIMARY KEY (tenant_id, return_key, version);


--
-- Name: pg_return_event pk_pg_return_event; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pg_return_event
    ADD CONSTRAINT pk_pg_return_event PRIMARY KEY (tenant_id, return_id, seq);


--
-- Name: pg_return_finding pk_pg_return_finding; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pg_return_finding
    ADD CONSTRAINT pk_pg_return_finding PRIMARY KEY (tenant_id, return_id, seq);


--
-- Name: pg_return_value pk_pg_return_value; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pg_return_value
    ADD CONSTRAINT pk_pg_return_value PRIMARY KEY (tenant_id, return_id, indicator_key);


--
-- Name: pg_target pk_pg_target; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pg_target
    ADD CONSTRAINT pk_pg_target PRIMARY KEY (tenant_id, target_id);


--
-- Name: pipeline_run pk_pipeline_run; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pipeline_run
    ADD CONSTRAINT pk_pipeline_run PRIMARY KEY (run_id);


--
-- Name: pipeline_schedule pk_pipeline_schedule; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pipeline_schedule
    ADD CONSTRAINT pk_pipeline_schedule PRIMARY KEY (tenant_id, pipeline_id);


--
-- Name: pipeline_step_run pk_pipeline_step_run; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pipeline_step_run
    ADD CONSTRAINT pk_pipeline_step_run PRIMARY KEY (run_id, step_id);


--
-- Name: port_batch pk_port_batch; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.port_batch
    ADD CONSTRAINT pk_port_batch PRIMARY KEY (id);


--
-- Name: port_batch_item pk_port_batch_item; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.port_batch_item
    ADD CONSTRAINT pk_port_batch_item PRIMARY KEY (batch_id, item_seq);


--
-- Name: port_case_ext_task pk_port_case_ext_task; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.port_case_ext_task
    ADD CONSTRAINT pk_port_case_ext_task PRIMARY KEY (id_);


--
-- Name: port_case_file_item pk_port_case_file_item; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.port_case_file_item
    ADD CONSTRAINT pk_port_case_file_item PRIMARY KEY (case_inst_id, item_id);


--
-- Name: port_case_migration pk_port_case_migration; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.port_case_migration
    ADD CONSTRAINT pk_port_case_migration PRIMARY KEY (id_);


--
-- Name: process_continuation pk_process_continuation; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.process_continuation
    ADD CONSTRAINT pk_process_continuation PRIMARY KEY (tenant_id, request_id);


--
-- Name: process_trace pk_process_trace; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.process_trace
    ADD CONSTRAINT pk_process_trace PRIMARY KEY (process_instance_id);


--
-- Name: reconciliation_attempt pk_reconciliation_attempt; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reconciliation_attempt
    ADD CONSTRAINT pk_reconciliation_attempt PRIMARY KEY (item_id);


--
-- Name: reconciliation_item pk_reconciliation_item; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reconciliation_item
    ADD CONSTRAINT pk_reconciliation_item PRIMARY KEY (id);


--
-- Name: reg_asset pk_reg_asset; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_asset
    ADD CONSTRAINT pk_reg_asset PRIMARY KEY (object_id);


--
-- Name: reg_asset_class pk_reg_asset_class; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_asset_class
    ADD CONSTRAINT pk_reg_asset_class PRIMARY KEY (tenant_id, class_key);


--
-- Name: reg_asset_movement pk_reg_asset_movement; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_asset_movement
    ADD CONSTRAINT pk_reg_asset_movement PRIMARY KEY (id);


--
-- Name: reg_certified_extract pk_reg_certified_extract; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_certified_extract
    ADD CONSTRAINT pk_reg_certified_extract PRIMARY KEY (id);


--
-- Name: reg_custody_event pk_reg_custody_event; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_custody_event
    ADD CONSTRAINT pk_reg_custody_event PRIMARY KEY (id);


--
-- Name: reg_custody_item pk_reg_custody_item; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_custody_item
    ADD CONSTRAINT pk_reg_custody_item PRIMARY KEY (object_id);


--
-- Name: reg_custody_transfer pk_reg_custody_transfer; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_custody_transfer
    ADD CONSTRAINT pk_reg_custody_transfer PRIMARY KEY (id);


--
-- Name: reg_disposal_order pk_reg_disposal_order; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_disposal_order
    ADD CONSTRAINT pk_reg_disposal_order PRIMARY KEY (id);


--
-- Name: reg_endorsement pk_reg_endorsement; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_endorsement
    ADD CONSTRAINT pk_reg_endorsement PRIMARY KEY (object_id, seq);


--
-- Name: reg_instrument_doc pk_reg_instrument_doc; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_instrument_doc
    ADD CONSTRAINT pk_reg_instrument_doc PRIMARY KEY (object_id, doc_seq);


--
-- Name: reg_maint_plan pk_reg_maint_plan; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_maint_plan
    ADD CONSTRAINT pk_reg_maint_plan PRIMARY KEY (id);


--
-- Name: reg_match_candidate pk_reg_match_candidate; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_match_candidate
    ADD CONSTRAINT pk_reg_match_candidate PRIMARY KEY (id);


--
-- Name: reg_merge_event pk_reg_merge_event; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_merge_event
    ADD CONSTRAINT pk_reg_merge_event PRIMARY KEY (id);


--
-- Name: reg_meter pk_reg_meter; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_meter
    ADD CONSTRAINT pk_reg_meter PRIMARY KEY (id);


--
-- Name: reg_meter_reading pk_reg_meter_reading; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_meter_reading
    ADD CONSTRAINT pk_reg_meter_reading PRIMARY KEY (id);


--
-- Name: reg_number_allocation pk_reg_number_allocation; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_number_allocation
    ADD CONSTRAINT pk_reg_number_allocation PRIMARY KEY (tenant_id, series_key, scope_key, period_key, seq_value);


--
-- Name: reg_number_counter pk_reg_number_counter; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_number_counter
    ADD CONSTRAINT pk_reg_number_counter PRIMARY KEY (tenant_id, series_key, scope_key, period_key);


--
-- Name: reg_number_series pk_reg_number_series; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_number_series
    ADD CONSTRAINT pk_reg_number_series PRIMARY KEY (tenant_id, series_key);


--
-- Name: reg_object pk_reg_object; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_object
    ADD CONSTRAINT pk_reg_object PRIMARY KEY (id);


--
-- Name: reg_object_type pk_reg_object_type; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_object_type
    ADD CONSTRAINT pk_reg_object_type PRIMARY KEY (tenant_id, type_key, version);


--
-- Name: reg_object_version pk_reg_object_version; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_object_version
    ADD CONSTRAINT pk_reg_object_version PRIMARY KEY (object_id, version);


--
-- Name: reg_party pk_reg_party; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_party
    ADD CONSTRAINT pk_reg_party PRIMARY KEY (id);


--
-- Name: reg_party_address pk_reg_party_address; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_party_address
    ADD CONSTRAINT pk_reg_party_address PRIMARY KEY (id);


--
-- Name: reg_party_block pk_reg_party_block; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_party_block
    ADD CONSTRAINT pk_reg_party_block PRIMARY KEY (tenant_id, block_key, party_id);


--
-- Name: reg_party_config pk_reg_party_config; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_party_config
    ADD CONSTRAINT pk_reg_party_config PRIMARY KEY (tenant_id, config_kind, config_key);


--
-- Name: reg_party_identifier pk_reg_party_identifier; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_party_identifier
    ADD CONSTRAINT pk_reg_party_identifier PRIMARY KEY (id);


--
-- Name: reg_party_relationship pk_reg_party_relationship; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_party_relationship
    ADD CONSTRAINT pk_reg_party_relationship PRIMARY KEY (id);


--
-- Name: reg_party_snapshot pk_reg_party_snapshot; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_party_snapshot
    ADD CONSTRAINT pk_reg_party_snapshot PRIMARY KEY (id);


--
-- Name: reg_register_book pk_reg_register_book; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_register_book
    ADD CONSTRAINT pk_reg_register_book PRIMARY KEY (id);


--
-- Name: reg_register_def pk_reg_register_def; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_register_def
    ADD CONSTRAINT pk_reg_register_def PRIMARY KEY (tenant_id, register_key);


--
-- Name: reg_register_entry pk_reg_register_entry; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_register_entry
    ADD CONSTRAINT pk_reg_register_entry PRIMARY KEY (book_id, entry_no);


--
-- Name: reg_verification pk_reg_verification; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_verification
    ADD CONSTRAINT pk_reg_verification PRIMARY KEY (code_hash);


--
-- Name: reg_work_order pk_reg_work_order; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reg_work_order
    ADD CONSTRAINT pk_reg_work_order PRIMARY KEY (id);


--
-- Name: res_allotment pk_res_allotment; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_allotment
    ADD CONSTRAINT pk_res_allotment PRIMARY KEY (tenant_id, allotment_id);


--
-- Name: res_blackout pk_res_blackout; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_blackout
    ADD CONSTRAINT pk_res_blackout PRIMARY KEY (tenant_id, blackout_id);


--
-- Name: res_booking pk_res_booking; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_booking
    ADD CONSTRAINT pk_res_booking PRIMARY KEY (tenant_id, booking_id);


--
-- Name: res_booking_seq pk_res_booking_seq; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_booking_seq
    ADD CONSTRAINT pk_res_booking_seq PRIMARY KEY (tenant_id, series, period);


--
-- Name: res_calendar pk_res_calendar; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_calendar
    ADD CONSTRAINT pk_res_calendar PRIMARY KEY (tenant_id, calendar_id);


--
-- Name: res_call_event pk_res_call_event; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_call_event
    ADD CONSTRAINT pk_res_call_event PRIMARY KEY (event_id);


--
-- Name: res_claim pk_res_claim; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_claim
    ADD CONSTRAINT pk_res_claim PRIMARY KEY (tenant_id, resource_id, slot_key, unit_no);


--
-- Name: res_counter pk_res_counter; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_counter
    ADD CONSTRAINT pk_res_counter PRIMARY KEY (tenant_id, counter_id);


--
-- Name: res_counter_skill pk_res_counter_skill; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_counter_skill
    ADD CONSTRAINT pk_res_counter_skill PRIMARY KEY (tenant_id, counter_id, skill);


--
-- Name: res_coverage_demand pk_res_coverage_demand; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_coverage_demand
    ADD CONSTRAINT pk_res_coverage_demand PRIMARY KEY (tenant_id, demand_id);


--
-- Name: res_draw pk_res_draw; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_draw
    ADD CONSTRAINT pk_res_draw PRIMARY KEY (tenant_id, draw_id);


--
-- Name: res_event pk_res_event; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_event
    ADD CONSTRAINT pk_res_event PRIMARY KEY (event_id);


--
-- Name: res_person_claim pk_res_person_claim; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_person_claim
    ADD CONSTRAINT pk_res_person_claim PRIMARY KEY (tenant_id, person_id, hour_key);


--
-- Name: res_resource pk_res_resource; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_resource
    ADD CONSTRAINT pk_res_resource PRIMARY KEY (tenant_id, resource_id);


--
-- Name: res_resource_attr pk_res_resource_attr; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_resource_attr
    ADD CONSTRAINT pk_res_resource_attr PRIMARY KEY (tenant_id, resource_id, attr_name, attr_value);


--
-- Name: res_roster_assignment pk_res_roster_assignment; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_roster_assignment
    ADD CONSTRAINT pk_res_roster_assignment PRIMARY KEY (tenant_id, assignment_id);


--
-- Name: res_roster_member pk_res_roster_member; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_roster_member
    ADD CONSTRAINT pk_res_roster_member PRIMARY KEY (tenant_id, period_id, person_id);


--
-- Name: res_roster_period pk_res_roster_period; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_roster_period
    ADD CONSTRAINT pk_res_roster_period PRIMARY KEY (tenant_id, period_id);


--
-- Name: res_rotation pk_res_rotation; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_rotation
    ADD CONSTRAINT pk_res_rotation PRIMARY KEY (tenant_id, rotation_id);


--
-- Name: res_service_point pk_res_service_point; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_service_point
    ADD CONSTRAINT pk_res_service_point PRIMARY KEY (tenant_id, service_point_id);


--
-- Name: res_shift_template pk_res_shift_template; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_shift_template
    ADD CONSTRAINT pk_res_shift_template PRIMARY KEY (tenant_id, shift_id);


--
-- Name: res_slot_template pk_res_slot_template; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_slot_template
    ADD CONSTRAINT pk_res_slot_template PRIMARY KEY (tenant_id, template_id);


--
-- Name: res_swap_request pk_res_swap_request; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_swap_request
    ADD CONSTRAINT pk_res_swap_request PRIMARY KEY (tenant_id, swap_id);


--
-- Name: res_sweep_lease pk_res_sweep_lease; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_sweep_lease
    ADD CONSTRAINT pk_res_sweep_lease PRIMARY KEY (tenant_id, sweeper);


--
-- Name: res_token pk_res_token; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_token
    ADD CONSTRAINT pk_res_token PRIMARY KEY (tenant_id, token_id);


--
-- Name: res_token_seq pk_res_token_seq; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_token_seq
    ADD CONSTRAINT pk_res_token_seq PRIMARY KEY (tenant_id, service_point_id, day_key, series);


--
-- Name: res_type pk_res_type; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_type
    ADD CONSTRAINT pk_res_type PRIMARY KEY (tenant_id, type_id);


--
-- Name: res_waitlist pk_res_waitlist; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.res_waitlist
    ADD CONSTRAINT pk_res_waitlist PRIMARY KEY (tenant_id, entry_id);


--
-- Name: rest_blob pk_rest_blob; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.rest_blob
    ADD CONSTRAINT pk_rest_blob PRIMARY KEY (tenant_id, blob_id);


--
-- Name: rest_document pk_rest_document; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.rest_document
    ADD CONSTRAINT pk_rest_document PRIMARY KEY (tenant_id, kind, doc_id);


--
-- Name: root_seq pk_root_seq; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.root_seq
    ADD CONSTRAINT pk_root_seq PRIMARY KEY (tenant_id, root_id);


--
-- Name: sangam_engine_incident pk_sangam_engine_incident; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sangam_engine_incident
    ADD CONSTRAINT pk_sangam_engine_incident PRIMARY KEY (incident_id);


--
-- Name: sangam_feel_binding pk_sangam_feel_binding; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sangam_feel_binding
    ADD CONSTRAINT pk_sangam_feel_binding PRIMARY KEY (definition_id);


--
-- Name: sangam_fetch_lock pk_sangam_fetch_lock; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sangam_fetch_lock
    ADD CONSTRAINT pk_sangam_fetch_lock PRIMARY KEY (topic);


--
-- Name: sangam_lease pk_sangam_lease; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sangam_lease
    ADD CONSTRAINT pk_sangam_lease PRIMARY KEY (work_id);


--
-- Name: sangam_pause pk_sangam_pause; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sangam_pause
    ADD CONSTRAINT pk_sangam_pause PRIMARY KEY (process_instance_id);


--
-- Name: sangam_timer_guard pk_sangam_timer_guard; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sangam_timer_guard
    ADD CONSTRAINT pk_sangam_timer_guard PRIMARY KEY (series_key);


--
-- Name: sec_api_token pk_sec_api_token; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_api_token
    ADD CONSTRAINT pk_sec_api_token PRIMARY KEY (token_id);


--
-- Name: sec_approval pk_sec_approval; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_approval
    ADD CONSTRAINT pk_sec_approval PRIMARY KEY (tenant_id, approval_id);


--
-- Name: sec_break_glass pk_sec_break_glass; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_break_glass
    ADD CONSTRAINT pk_sec_break_glass PRIMARY KEY (tenant_id, grant_id);


--
-- Name: sec_bulk_plan pk_sec_bulk_plan; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_bulk_plan
    ADD CONSTRAINT pk_sec_bulk_plan PRIMARY KEY (tenant_id, plan_id);


--
-- Name: sec_case_actor pk_sec_case_actor; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_case_actor
    ADD CONSTRAINT pk_sec_case_actor PRIMARY KEY (tenant_id, case_id, duty, person_id, seat_id);


--
-- Name: sec_client_jti pk_sec_client_jti; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_client_jti
    ADD CONSTRAINT pk_sec_client_jti PRIMARY KEY (replay_key);


--
-- Name: sec_field_rule pk_sec_field_rule; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_field_rule
    ADD CONSTRAINT pk_sec_field_rule PRIMARY KEY (tenant_id, resource_type, scope_key, field_name);


--
-- Name: sec_group pk_sec_group; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_group
    ADD CONSTRAINT pk_sec_group PRIMARY KEY (tenant_id, group_id);


--
-- Name: sec_group_member pk_sec_group_member; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_group_member
    ADD CONSTRAINT pk_sec_group_member PRIMARY KEY (tenant_id, group_id, person_id);


--
-- Name: sec_leave pk_sec_leave; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_leave
    ADD CONSTRAINT pk_sec_leave PRIMARY KEY (tenant_id, leave_id);


--
-- Name: sec_org_level pk_sec_org_level; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_org_level
    ADD CONSTRAINT pk_sec_org_level PRIMARY KEY (tenant_id, level_no);


--
-- Name: sec_org_unit pk_sec_org_unit; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_org_unit
    ADD CONSTRAINT pk_sec_org_unit PRIMARY KEY (tenant_id, unit_id);


--
-- Name: sec_org_unit_name pk_sec_org_unit_name; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_org_unit_name
    ADD CONSTRAINT pk_sec_org_unit_name PRIMARY KEY (tenant_id, unit_id, valid_from);


--
-- Name: sec_org_unit_parent pk_sec_org_unit_parent; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_org_unit_parent
    ADD CONSTRAINT pk_sec_org_unit_parent PRIMARY KEY (tenant_id, unit_id, valid_from);


--
-- Name: sec_person pk_sec_person; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_person
    ADD CONSTRAINT pk_sec_person PRIMARY KEY (tenant_id, person_id);


--
-- Name: sec_policy pk_sec_policy; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_policy
    ADD CONSTRAINT pk_sec_policy PRIMARY KEY (tenant_id, policy_id);


--
-- Name: sec_policy_change pk_sec_policy_change; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_policy_change
    ADD CONSTRAINT pk_sec_policy_change PRIMARY KEY (tenant_id, change_id);


--
-- Name: sec_posting pk_sec_posting; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_posting
    ADD CONSTRAINT pk_sec_posting PRIMARY KEY (tenant_id, posting_id);


--
-- Name: sec_power_table pk_sec_power_table; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_power_table
    ADD CONSTRAINT pk_sec_power_table PRIMARY KEY (tenant_id, table_key, version);


--
-- Name: sec_privilege pk_sec_privilege; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_privilege
    ADD CONSTRAINT pk_sec_privilege PRIMARY KEY (tenant_id, privilege_id);


--
-- Name: sec_privilege_mapping pk_sec_privilege_mapping; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_privilege_mapping
    ADD CONSTRAINT pk_sec_privilege_mapping PRIMARY KEY (tenant_id, privilege_id, principal_id);


--
-- Name: sec_reencrypt_progress pk_sec_reencrypt_progress; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_reencrypt_progress
    ADD CONSTRAINT pk_sec_reencrypt_progress PRIMARY KEY (tenant_id, source);


--
-- Name: sec_role pk_sec_role; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_role
    ADD CONSTRAINT pk_sec_role PRIMARY KEY (tenant_id, role_id);


--
-- Name: sec_role_binding pk_sec_role_binding; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_role_binding
    ADD CONSTRAINT pk_sec_role_binding PRIMARY KEY (tenant_id, binding_id);


--
-- Name: sec_scim_resource pk_sec_scim_resource; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_scim_resource
    ADD CONSTRAINT pk_sec_scim_resource PRIMARY KEY (tenant_id, resource_type, resource_id);


--
-- Name: sec_seat pk_sec_seat; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_seat
    ADD CONSTRAINT pk_sec_seat PRIMARY KEY (tenant_id, seat_id);


--
-- Name: sec_seat_placement pk_sec_seat_placement; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_seat_placement
    ADD CONSTRAINT pk_sec_seat_placement PRIMARY KEY (tenant_id, seat_id, valid_from);


--
-- Name: sec_sod_exception pk_sec_sod_exception; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_sod_exception
    ADD CONSTRAINT pk_sec_sod_exception PRIMARY KEY (tenant_id, exception_id);


--
-- Name: sec_tenant pk_sec_tenant; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_tenant
    ADD CONSTRAINT pk_sec_tenant PRIMARY KEY (tenant_id);


--
-- Name: sec_tenant_checklist pk_sec_tenant_checklist; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_tenant_checklist
    ADD CONSTRAINT pk_sec_tenant_checklist PRIMARY KEY (tenant_id, item);


--
-- Name: sec_tenant_key pk_sec_tenant_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_tenant_key
    ADD CONSTRAINT pk_sec_tenant_key PRIMARY KEY (tenant_id, version);


--
-- Name: sec_tenant_quota_window pk_sec_tenant_quota_window; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_tenant_quota_window
    ADD CONSTRAINT pk_sec_tenant_quota_window PRIMARY KEY (tenant_id, quota_name, window_start);


--
-- Name: sec_worker_binding pk_sec_worker_binding; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sec_worker_binding
    ADD CONSTRAINT pk_sec_worker_binding PRIMARY KEY (tenant_id, worker_person_id, topic);


--
-- Name: shared_deployment pk_shared_deployment; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.shared_deployment
    ADD CONSTRAINT pk_shared_deployment PRIMARY KEY (deployment_id);


--
-- Name: sla_instance pk_sla_instance; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sla_instance
    ADD CONSTRAINT pk_sla_instance PRIMARY KEY (id);


--
-- Name: task_lifecycle pk_task_lifecycle; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.task_lifecycle
    ADD CONSTRAINT pk_task_lifecycle PRIMARY KEY (task_id);


--
-- Name: team_task_filter pk_team_task_filter; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.team_task_filter
    ADD CONSTRAINT pk_team_task_filter PRIMARY KEY (tenant_id, filter_id);


--
-- Name: telemetry_device pk_telemetry_device; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.telemetry_device
    ADD CONSTRAINT pk_telemetry_device PRIMARY KEY (tenant_id, device_id);


--
-- Name: tenant_custom_field pk_tenant_custom_field; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tenant_custom_field
    ADD CONSTRAINT pk_tenant_custom_field PRIMARY KEY (tenant_id, object_type, field_key, version);


--
-- Name: tombstone pk_tombstone; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tombstone
    ADD CONSTRAINT pk_tombstone PRIMARY KEY (tenant_id, task_id);


--
-- Name: unique_start pk_unique_start; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.unique_start
    ADD CONSTRAINT pk_unique_start PRIMARY KEY (tenant_id, definition_key, business_key);


--
-- Name: work_step pk_work_step; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.work_step
    ADD CONSTRAINT pk_work_step PRIMARY KEY (operation_id, step_name);


--
-- Name: act_hi_bat_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_hi_bat_rm_time ON public.act_hi_batch USING btree (removal_time_);


--
-- Name: act_hi_ext_task_log_proc_def_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_hi_ext_task_log_proc_def_key ON public.act_hi_ext_task_log USING btree (proc_def_key_);


--
-- Name: act_hi_ext_task_log_procdef; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_hi_ext_task_log_procdef ON public.act_hi_ext_task_log USING btree (proc_def_id_);


--
-- Name: act_hi_ext_task_log_procinst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_hi_ext_task_log_procinst ON public.act_hi_ext_task_log USING btree (proc_inst_id_);


--
-- Name: act_hi_ext_task_log_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_hi_ext_task_log_rm_time ON public.act_hi_ext_task_log USING btree (removal_time_);


--
-- Name: act_hi_ext_task_log_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_hi_ext_task_log_root_pi ON public.act_hi_ext_task_log USING btree (root_proc_inst_id_);


--
-- Name: act_hi_ext_task_log_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_hi_ext_task_log_tenant_id ON public.act_hi_ext_task_log USING btree (tenant_id_);


--
-- Name: act_idx_athrz_procedef; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_athrz_procedef ON public.act_ru_identitylink USING btree (proc_def_id_);


--
-- Name: act_idx_auth_group_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_auth_group_id ON public.act_ru_authorization USING btree (group_id_);


--
-- Name: act_idx_auth_resource_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_auth_resource_id ON public.act_ru_authorization USING btree (resource_id_);


--
-- Name: act_idx_auth_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_auth_rm_time ON public.act_ru_authorization USING btree (removal_time_);


--
-- Name: act_idx_auth_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_auth_root_pi ON public.act_ru_authorization USING btree (root_proc_inst_id_);


--
-- Name: act_idx_batch_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_batch_id ON public.act_ru_variable USING btree (batch_id_);


--
-- Name: act_idx_batch_job_def; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_batch_job_def ON public.act_ru_batch USING btree (batch_job_def_id_);


--
-- Name: act_idx_batch_monitor_job_def; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_batch_monitor_job_def ON public.act_ru_batch USING btree (monitor_job_def_id_);


--
-- Name: act_idx_batch_seed_job_def; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_batch_seed_job_def ON public.act_ru_batch USING btree (seed_job_def_id_);


--
-- Name: act_idx_bytear_depl; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_bytear_depl ON public.act_ge_bytearray USING btree (deployment_id_);


--
-- Name: act_idx_bytearray_name; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_bytearray_name ON public.act_ge_bytearray USING btree (name_);


--
-- Name: act_idx_bytearray_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_bytearray_rm_time ON public.act_ge_bytearray USING btree (removal_time_);


--
-- Name: act_idx_bytearray_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_bytearray_root_pi ON public.act_ge_bytearray USING btree (root_proc_inst_id_);


--
-- Name: act_idx_case_def_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_case_def_tenant_id ON public.act_re_case_def USING btree (tenant_id_);


--
-- Name: act_idx_case_exe_case_def; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_case_exe_case_def ON public.act_ru_case_execution USING btree (case_def_id_);


--
-- Name: act_idx_case_exe_case_inst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_case_exe_case_inst ON public.act_ru_case_execution USING btree (case_inst_id_);


--
-- Name: act_idx_case_exe_parent; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_case_exe_parent ON public.act_ru_case_execution USING btree (parent_id_);


--
-- Name: act_idx_case_exec_buskey; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_case_exec_buskey ON public.act_ru_case_execution USING btree (business_key_);


--
-- Name: act_idx_case_exec_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_case_exec_tenant_id ON public.act_ru_case_execution USING btree (tenant_id_);


--
-- Name: act_idx_case_sentry_case_exec; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_case_sentry_case_exec ON public.act_ru_case_sentry_part USING btree (case_exec_id_);


--
-- Name: act_idx_case_sentry_case_inst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_case_sentry_case_inst ON public.act_ru_case_sentry_part USING btree (case_inst_id_);


--
-- Name: act_idx_dec_def_req_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_dec_def_req_id ON public.act_re_decision_def USING btree (dec_req_id_);


--
-- Name: act_idx_dec_def_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_dec_def_tenant_id ON public.act_re_decision_def USING btree (tenant_id_);


--
-- Name: act_idx_dec_req_def_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_dec_req_def_tenant_id ON public.act_re_decision_req_def USING btree (tenant_id_);


--
-- Name: act_idx_deployment_name; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_deployment_name ON public.act_re_deployment USING btree (name_);


--
-- Name: act_idx_deployment_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_deployment_tenant_id ON public.act_re_deployment USING btree (tenant_id_);


--
-- Name: act_idx_event_subscr; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_event_subscr ON public.act_ru_event_subscr USING btree (execution_id_);


--
-- Name: act_idx_event_subscr_config_; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_event_subscr_config_ ON public.act_ru_event_subscr USING btree (configuration_);


--
-- Name: act_idx_event_subscr_evt_name; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_event_subscr_evt_name ON public.act_ru_event_subscr USING btree (event_name_);


--
-- Name: act_idx_event_subscr_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_event_subscr_tenant_id ON public.act_ru_event_subscr USING btree (tenant_id_);


--
-- Name: act_idx_exe_parent; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_exe_parent ON public.act_ru_execution USING btree (parent_id_);


--
-- Name: act_idx_exe_procdef; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_exe_procdef ON public.act_ru_execution USING btree (proc_def_id_);


--
-- Name: act_idx_exe_procinst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_exe_procinst ON public.act_ru_execution USING btree (proc_inst_id_);


--
-- Name: act_idx_exe_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_exe_root_pi ON public.act_ru_execution USING btree (root_proc_inst_id_);


--
-- Name: act_idx_exe_super; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_exe_super ON public.act_ru_execution USING btree (super_exec_);


--
-- Name: act_idx_exec_buskey; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_exec_buskey ON public.act_ru_execution USING btree (business_key_);


--
-- Name: act_idx_exec_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_exec_tenant_id ON public.act_ru_execution USING btree (tenant_id_);


--
-- Name: act_idx_ext_task_err_details; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_ext_task_err_details ON public.act_ru_ext_task USING btree (error_details_id_);


--
-- Name: act_idx_ext_task_exec; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_ext_task_exec ON public.act_ru_ext_task USING btree (execution_id_);


--
-- Name: act_idx_ext_task_priority; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_ext_task_priority ON public.act_ru_ext_task USING btree (priority_);


--
-- Name: act_idx_ext_task_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_ext_task_tenant_id ON public.act_ru_ext_task USING btree (tenant_id_);


--
-- Name: act_idx_ext_task_topic; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_ext_task_topic ON public.act_ru_ext_task USING btree (topic_name_);


--
-- Name: act_idx_hi_act_inst_comp; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_act_inst_comp ON public.act_hi_actinst USING btree (execution_id_, act_id_, end_time_, id_);


--
-- Name: act_idx_hi_act_inst_end; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_act_inst_end ON public.act_hi_actinst USING btree (end_time_);


--
-- Name: act_idx_hi_act_inst_proc_def_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_act_inst_proc_def_key ON public.act_hi_actinst USING btree (proc_def_key_);


--
-- Name: act_idx_hi_act_inst_procinst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_act_inst_procinst ON public.act_hi_actinst USING btree (proc_inst_id_, act_id_);


--
-- Name: act_idx_hi_act_inst_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_act_inst_rm_time ON public.act_hi_actinst USING btree (removal_time_);


--
-- Name: act_idx_hi_act_inst_start_end; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_act_inst_start_end ON public.act_hi_actinst USING btree (start_time_, end_time_);


--
-- Name: act_idx_hi_act_inst_stats; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_act_inst_stats ON public.act_hi_actinst USING btree (proc_def_id_, proc_inst_id_, act_id_, end_time_, act_inst_state_);


--
-- Name: act_idx_hi_act_inst_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_act_inst_tenant_id ON public.act_hi_actinst USING btree (tenant_id_);


--
-- Name: act_idx_hi_actinst_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_actinst_root_pi ON public.act_hi_actinst USING btree (root_proc_inst_id_);


--
-- Name: act_idx_hi_ai_pdefid_end_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_ai_pdefid_end_time ON public.act_hi_actinst USING btree (proc_def_id_, end_time_);


--
-- Name: act_idx_hi_attachment_content; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_attachment_content ON public.act_hi_attachment USING btree (content_id_);


--
-- Name: act_idx_hi_attachment_procinst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_attachment_procinst ON public.act_hi_attachment USING btree (proc_inst_id_);


--
-- Name: act_idx_hi_attachment_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_attachment_rm_time ON public.act_hi_attachment USING btree (removal_time_);


--
-- Name: act_idx_hi_attachment_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_attachment_root_pi ON public.act_hi_attachment USING btree (root_proc_inst_id_);


--
-- Name: act_idx_hi_attachment_task; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_attachment_task ON public.act_hi_attachment USING btree (task_id_);


--
-- Name: act_idx_hi_cas_a_i_comp; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_cas_a_i_comp ON public.act_hi_caseactinst USING btree (case_act_id_, end_time_, id_);


--
-- Name: act_idx_hi_cas_a_i_create; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_cas_a_i_create ON public.act_hi_caseactinst USING btree (create_time_);


--
-- Name: act_idx_hi_cas_a_i_end; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_cas_a_i_end ON public.act_hi_caseactinst USING btree (end_time_);


--
-- Name: act_idx_hi_cas_a_i_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_cas_a_i_tenant_id ON public.act_hi_caseactinst USING btree (tenant_id_);


--
-- Name: act_idx_hi_cas_i_buskey; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_cas_i_buskey ON public.act_hi_caseinst USING btree (business_key_);


--
-- Name: act_idx_hi_cas_i_close; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_cas_i_close ON public.act_hi_caseinst USING btree (close_time_);


--
-- Name: act_idx_hi_cas_i_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_cas_i_tenant_id ON public.act_hi_caseinst USING btree (tenant_id_);


--
-- Name: act_idx_hi_casevar_case_inst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_casevar_case_inst ON public.act_hi_varinst USING btree (case_inst_id_);


--
-- Name: act_idx_hi_comment_procinst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_comment_procinst ON public.act_hi_comment USING btree (proc_inst_id_);


--
-- Name: act_idx_hi_comment_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_comment_rm_time ON public.act_hi_comment USING btree (removal_time_);


--
-- Name: act_idx_hi_comment_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_comment_root_pi ON public.act_hi_comment USING btree (root_proc_inst_id_);


--
-- Name: act_idx_hi_comment_task; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_comment_task ON public.act_hi_comment USING btree (task_id_);


--
-- Name: act_idx_hi_dec_in_clause; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_in_clause ON public.act_hi_dec_in USING btree (dec_inst_id_, clause_id_);


--
-- Name: act_idx_hi_dec_in_inst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_in_inst ON public.act_hi_dec_in USING btree (dec_inst_id_);


--
-- Name: act_idx_hi_dec_in_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_in_rm_time ON public.act_hi_dec_in USING btree (removal_time_);


--
-- Name: act_idx_hi_dec_in_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_in_root_pi ON public.act_hi_dec_in USING btree (root_proc_inst_id_);


--
-- Name: act_idx_hi_dec_inst_act; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_inst_act ON public.act_hi_decinst USING btree (act_id_);


--
-- Name: act_idx_hi_dec_inst_act_inst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_inst_act_inst ON public.act_hi_decinst USING btree (act_inst_id_);


--
-- Name: act_idx_hi_dec_inst_ci; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_inst_ci ON public.act_hi_decinst USING btree (case_inst_id_);


--
-- Name: act_idx_hi_dec_inst_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_inst_id ON public.act_hi_decinst USING btree (dec_def_id_);


--
-- Name: act_idx_hi_dec_inst_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_inst_key ON public.act_hi_decinst USING btree (dec_def_key_);


--
-- Name: act_idx_hi_dec_inst_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_inst_pi ON public.act_hi_decinst USING btree (proc_inst_id_);


--
-- Name: act_idx_hi_dec_inst_req_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_inst_req_id ON public.act_hi_decinst USING btree (dec_req_id_);


--
-- Name: act_idx_hi_dec_inst_req_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_inst_req_key ON public.act_hi_decinst USING btree (dec_req_key_);


--
-- Name: act_idx_hi_dec_inst_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_inst_rm_time ON public.act_hi_decinst USING btree (removal_time_);


--
-- Name: act_idx_hi_dec_inst_root_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_inst_root_id ON public.act_hi_decinst USING btree (root_dec_inst_id_);


--
-- Name: act_idx_hi_dec_inst_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_inst_root_pi ON public.act_hi_decinst USING btree (root_proc_inst_id_);


--
-- Name: act_idx_hi_dec_inst_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_inst_tenant_id ON public.act_hi_decinst USING btree (tenant_id_);


--
-- Name: act_idx_hi_dec_inst_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_inst_time ON public.act_hi_decinst USING btree (eval_time_);


--
-- Name: act_idx_hi_dec_out_inst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_out_inst ON public.act_hi_dec_out USING btree (dec_inst_id_);


--
-- Name: act_idx_hi_dec_out_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_out_rm_time ON public.act_hi_dec_out USING btree (removal_time_);


--
-- Name: act_idx_hi_dec_out_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_out_root_pi ON public.act_hi_dec_out USING btree (root_proc_inst_id_);


--
-- Name: act_idx_hi_dec_out_rule; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_dec_out_rule ON public.act_hi_dec_out USING btree (rule_order_, clause_id_);


--
-- Name: act_idx_hi_detail_act_inst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_detail_act_inst ON public.act_hi_detail USING btree (act_inst_id_);


--
-- Name: act_idx_hi_detail_bytear; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_detail_bytear ON public.act_hi_detail USING btree (bytearray_id_);


--
-- Name: act_idx_hi_detail_case_exec; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_detail_case_exec ON public.act_hi_detail USING btree (case_execution_id_);


--
-- Name: act_idx_hi_detail_case_inst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_detail_case_inst ON public.act_hi_detail USING btree (case_inst_id_);


--
-- Name: act_idx_hi_detail_name; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_detail_name ON public.act_hi_detail USING btree (name_);


--
-- Name: act_idx_hi_detail_proc_def_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_detail_proc_def_key ON public.act_hi_detail USING btree (proc_def_key_);


--
-- Name: act_idx_hi_detail_proc_inst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_detail_proc_inst ON public.act_hi_detail USING btree (proc_inst_id_);


--
-- Name: act_idx_hi_detail_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_detail_rm_time ON public.act_hi_detail USING btree (removal_time_);


--
-- Name: act_idx_hi_detail_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_detail_root_pi ON public.act_hi_detail USING btree (root_proc_inst_id_);


--
-- Name: act_idx_hi_detail_task_bytear; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_detail_task_bytear ON public.act_hi_detail USING btree (bytearray_id_, task_id_);


--
-- Name: act_idx_hi_detail_task_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_detail_task_id ON public.act_hi_detail USING btree (task_id_);


--
-- Name: act_idx_hi_detail_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_detail_tenant_id ON public.act_hi_detail USING btree (tenant_id_);


--
-- Name: act_idx_hi_detail_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_detail_time ON public.act_hi_detail USING btree (time_);


--
-- Name: act_idx_hi_detail_var_inst_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_detail_var_inst_id ON public.act_hi_detail USING btree (var_inst_id_);


--
-- Name: act_idx_hi_exttasklog_errordet; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_exttasklog_errordet ON public.act_hi_ext_task_log USING btree (error_details_id_);


--
-- Name: act_idx_hi_ident_link_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_ident_link_rm_time ON public.act_hi_identitylink USING btree (removal_time_);


--
-- Name: act_idx_hi_ident_link_task; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_ident_link_task ON public.act_hi_identitylink USING btree (task_id_);


--
-- Name: act_idx_hi_ident_lnk_group; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_ident_lnk_group ON public.act_hi_identitylink USING btree (group_id_);


--
-- Name: act_idx_hi_ident_lnk_proc_def_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_ident_lnk_proc_def_key ON public.act_hi_identitylink USING btree (proc_def_key_);


--
-- Name: act_idx_hi_ident_lnk_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_ident_lnk_root_pi ON public.act_hi_identitylink USING btree (root_proc_inst_id_);


--
-- Name: act_idx_hi_ident_lnk_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_ident_lnk_tenant_id ON public.act_hi_identitylink USING btree (tenant_id_);


--
-- Name: act_idx_hi_ident_lnk_timestamp; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_ident_lnk_timestamp ON public.act_hi_identitylink USING btree (timestamp_);


--
-- Name: act_idx_hi_ident_lnk_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_ident_lnk_user ON public.act_hi_identitylink USING btree (user_id_);


--
-- Name: act_idx_hi_incident_create_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_incident_create_time ON public.act_hi_incident USING btree (create_time_);


--
-- Name: act_idx_hi_incident_end_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_incident_end_time ON public.act_hi_incident USING btree (end_time_);


--
-- Name: act_idx_hi_incident_proc_def_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_incident_proc_def_key ON public.act_hi_incident USING btree (proc_def_key_);


--
-- Name: act_idx_hi_incident_procinst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_incident_procinst ON public.act_hi_incident USING btree (proc_inst_id_);


--
-- Name: act_idx_hi_incident_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_incident_rm_time ON public.act_hi_incident USING btree (removal_time_);


--
-- Name: act_idx_hi_incident_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_incident_root_pi ON public.act_hi_incident USING btree (root_proc_inst_id_);


--
-- Name: act_idx_hi_incident_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_incident_tenant_id ON public.act_hi_incident USING btree (tenant_id_);


--
-- Name: act_idx_hi_job_log_ex_stack; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_job_log_ex_stack ON public.act_hi_job_log USING btree (job_exception_stack_id_);


--
-- Name: act_idx_hi_job_log_job_conf; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_job_log_job_conf ON public.act_hi_job_log USING btree (job_def_configuration_);


--
-- Name: act_idx_hi_job_log_job_def_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_job_log_job_def_id ON public.act_hi_job_log USING btree (job_def_id_);


--
-- Name: act_idx_hi_job_log_proc_def_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_job_log_proc_def_key ON public.act_hi_job_log USING btree (process_def_key_);


--
-- Name: act_idx_hi_job_log_procdef; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_job_log_procdef ON public.act_hi_job_log USING btree (process_def_id_);


--
-- Name: act_idx_hi_job_log_procinst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_job_log_procinst ON public.act_hi_job_log USING btree (process_instance_id_);


--
-- Name: act_idx_hi_job_log_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_job_log_rm_time ON public.act_hi_job_log USING btree (removal_time_);


--
-- Name: act_idx_hi_job_log_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_job_log_root_pi ON public.act_hi_job_log USING btree (root_proc_inst_id_);


--
-- Name: act_idx_hi_job_log_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_job_log_tenant_id ON public.act_hi_job_log USING btree (tenant_id_);


--
-- Name: act_idx_hi_op_log_entity_type; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_op_log_entity_type ON public.act_hi_op_log USING btree (entity_type_);


--
-- Name: act_idx_hi_op_log_op_type; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_op_log_op_type ON public.act_hi_op_log USING btree (operation_type_);


--
-- Name: act_idx_hi_op_log_procdef; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_op_log_procdef ON public.act_hi_op_log USING btree (proc_def_id_);


--
-- Name: act_idx_hi_op_log_procinst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_op_log_procinst ON public.act_hi_op_log USING btree (proc_inst_id_);


--
-- Name: act_idx_hi_op_log_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_op_log_rm_time ON public.act_hi_op_log USING btree (removal_time_);


--
-- Name: act_idx_hi_op_log_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_op_log_root_pi ON public.act_hi_op_log USING btree (root_proc_inst_id_);


--
-- Name: act_idx_hi_op_log_task; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_op_log_task ON public.act_hi_op_log USING btree (task_id_);


--
-- Name: act_idx_hi_op_log_timestamp; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_op_log_timestamp ON public.act_hi_op_log USING btree (timestamp_);


--
-- Name: act_idx_hi_op_log_user_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_op_log_user_id ON public.act_hi_op_log USING btree (user_id_);


--
-- Name: act_idx_hi_pi_pdefid_end_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_pi_pdefid_end_time ON public.act_hi_procinst USING btree (proc_def_id_, end_time_);


--
-- Name: act_idx_hi_pro_i_buskey; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_pro_i_buskey ON public.act_hi_procinst USING btree (business_key_);


--
-- Name: act_idx_hi_pro_inst_end; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_pro_inst_end ON public.act_hi_procinst USING btree (end_time_);


--
-- Name: act_idx_hi_pro_inst_proc_def_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_pro_inst_proc_def_key ON public.act_hi_procinst USING btree (proc_def_key_);


--
-- Name: act_idx_hi_pro_inst_proc_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_pro_inst_proc_time ON public.act_hi_procinst USING btree (start_time_, end_time_);


--
-- Name: act_idx_hi_pro_inst_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_pro_inst_rm_time ON public.act_hi_procinst USING btree (removal_time_);


--
-- Name: act_idx_hi_pro_inst_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_pro_inst_root_pi ON public.act_hi_procinst USING btree (root_proc_inst_id_);


--
-- Name: act_idx_hi_pro_inst_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_pro_inst_tenant_id ON public.act_hi_procinst USING btree (tenant_id_);


--
-- Name: act_idx_hi_pro_rst_pro_inst_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_pro_rst_pro_inst_id ON public.act_hi_procinst USING btree (restarted_proc_inst_id_);


--
-- Name: act_idx_hi_procvar_name_type; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_procvar_name_type ON public.act_hi_varinst USING btree (name_, var_type_);


--
-- Name: act_idx_hi_procvar_proc_inst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_procvar_proc_inst ON public.act_hi_varinst USING btree (proc_inst_id_);


--
-- Name: act_idx_hi_task_inst_end; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_task_inst_end ON public.act_hi_taskinst USING btree (end_time_);


--
-- Name: act_idx_hi_task_inst_proc_def_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_task_inst_proc_def_key ON public.act_hi_taskinst USING btree (proc_def_key_);


--
-- Name: act_idx_hi_task_inst_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_task_inst_rm_time ON public.act_hi_taskinst USING btree (removal_time_);


--
-- Name: act_idx_hi_task_inst_start; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_task_inst_start ON public.act_hi_taskinst USING btree (start_time_);


--
-- Name: act_idx_hi_task_inst_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_task_inst_tenant_id ON public.act_hi_taskinst USING btree (tenant_id_);


--
-- Name: act_idx_hi_taskinst_procinst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_taskinst_procinst ON public.act_hi_taskinst USING btree (proc_inst_id_);


--
-- Name: act_idx_hi_taskinst_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_taskinst_root_pi ON public.act_hi_taskinst USING btree (root_proc_inst_id_);


--
-- Name: act_idx_hi_taskinstid_procinst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_taskinstid_procinst ON public.act_hi_taskinst USING btree (id_, proc_inst_id_);


--
-- Name: act_idx_hi_var_inst_proc_def_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_var_inst_proc_def_key ON public.act_hi_varinst USING btree (proc_def_key_);


--
-- Name: act_idx_hi_var_inst_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_var_inst_tenant_id ON public.act_hi_varinst USING btree (tenant_id_);


--
-- Name: act_idx_hi_var_pi_name_type; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_var_pi_name_type ON public.act_hi_varinst USING btree (proc_inst_id_, name_, var_type_);


--
-- Name: act_idx_hi_varinst_act_inst_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_varinst_act_inst_id ON public.act_hi_varinst USING btree (act_inst_id_);


--
-- Name: act_idx_hi_varinst_bytear; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_varinst_bytear ON public.act_hi_varinst USING btree (bytearray_id_);


--
-- Name: act_idx_hi_varinst_name; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_varinst_name ON public.act_hi_varinst USING btree (name_);


--
-- Name: act_idx_hi_varinst_rm_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_varinst_rm_time ON public.act_hi_varinst USING btree (removal_time_);


--
-- Name: act_idx_hi_varinst_root_pi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_hi_varinst_root_pi ON public.act_hi_varinst USING btree (root_proc_inst_id_);


--
-- Name: act_idx_ident_lnk_group; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_ident_lnk_group ON public.act_ru_identitylink USING btree (group_id_);


--
-- Name: act_idx_ident_lnk_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_ident_lnk_user ON public.act_ru_identitylink USING btree (user_id_);


--
-- Name: act_idx_inc_causeincid; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_inc_causeincid ON public.act_ru_incident USING btree (cause_incident_id_);


--
-- Name: act_idx_inc_configuration; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_inc_configuration ON public.act_ru_incident USING btree (configuration_);


--
-- Name: act_idx_inc_exid; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_inc_exid ON public.act_ru_incident USING btree (execution_id_);


--
-- Name: act_idx_inc_job_def; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_inc_job_def ON public.act_ru_incident USING btree (job_def_id_);


--
-- Name: act_idx_inc_procdefid; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_inc_procdefid ON public.act_ru_incident USING btree (proc_def_id_);


--
-- Name: act_idx_inc_procinstid; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_inc_procinstid ON public.act_ru_incident USING btree (proc_inst_id_);


--
-- Name: act_idx_inc_rootcauseincid; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_inc_rootcauseincid ON public.act_ru_incident USING btree (root_cause_incident_id_);


--
-- Name: act_idx_inc_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_inc_tenant_id ON public.act_ru_incident USING btree (tenant_id_);


--
-- Name: act_idx_job_exception; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_job_exception ON public.act_ru_job USING btree (exception_stack_id_);


--
-- Name: act_idx_job_execution_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_job_execution_id ON public.act_ru_job USING btree (execution_id_);


--
-- Name: act_idx_job_handler; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_job_handler ON public.act_ru_job USING btree (handler_type_, handler_cfg_);


--
-- Name: act_idx_job_handler_type; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_job_handler_type ON public.act_ru_job USING btree (handler_type_);


--
-- Name: act_idx_job_job_def_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_job_job_def_id ON public.act_ru_job USING btree (job_def_id_);


--
-- Name: act_idx_job_procinst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_job_procinst ON public.act_ru_job USING btree (process_instance_id_);


--
-- Name: act_idx_job_root_procinst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_job_root_procinst ON public.act_ru_job USING btree (root_proc_inst_id_);


--
-- Name: act_idx_job_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_job_tenant_id ON public.act_ru_job USING btree (tenant_id_);


--
-- Name: act_idx_jobdef_proc_def_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_jobdef_proc_def_id ON public.act_ru_jobdef USING btree (proc_def_id_);


--
-- Name: act_idx_jobdef_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_jobdef_tenant_id ON public.act_ru_jobdef USING btree (tenant_id_);


--
-- Name: act_idx_memb_group; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_memb_group ON public.act_id_membership USING btree (group_id_);


--
-- Name: act_idx_memb_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_memb_user ON public.act_id_membership USING btree (user_id_);


--
-- Name: act_idx_meter_log; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_meter_log ON public.act_ru_meter_log USING btree (name_, timestamp_);


--
-- Name: act_idx_meter_log_ms; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_meter_log_ms ON public.act_ru_meter_log USING btree (milliseconds_);


--
-- Name: act_idx_meter_log_name_ms; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_meter_log_name_ms ON public.act_ru_meter_log USING btree (name_, milliseconds_);


--
-- Name: act_idx_meter_log_report; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_meter_log_report ON public.act_ru_meter_log USING btree (name_, reporter_, milliseconds_);


--
-- Name: act_idx_meter_log_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_meter_log_time ON public.act_ru_meter_log USING btree (timestamp_);


--
-- Name: act_idx_procdef_deployment_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_procdef_deployment_id ON public.act_re_procdef USING btree (deployment_id_);


--
-- Name: act_idx_procdef_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_procdef_tenant_id ON public.act_re_procdef USING btree (tenant_id_);


--
-- Name: act_idx_procdef_ver_tag; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_procdef_ver_tag ON public.act_re_procdef USING btree (version_tag_);


--
-- Name: act_idx_task_assignee; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_task_assignee ON public.act_ru_task USING btree (assignee_);


--
-- Name: act_idx_task_case_def_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_task_case_def_id ON public.act_ru_task USING btree (case_def_id_);


--
-- Name: act_idx_task_case_exec; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_task_case_exec ON public.act_ru_task USING btree (case_execution_id_);


--
-- Name: act_idx_task_create; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_task_create ON public.act_ru_task USING btree (create_time_);


--
-- Name: act_idx_task_exec; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_task_exec ON public.act_ru_task USING btree (execution_id_);


--
-- Name: act_idx_task_last_updated; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_task_last_updated ON public.act_ru_task USING btree (last_updated_);


--
-- Name: act_idx_task_meter_log_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_task_meter_log_time ON public.act_ru_task_meter_log USING btree (timestamp_);


--
-- Name: act_idx_task_owner; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_task_owner ON public.act_ru_task USING btree (owner_);


--
-- Name: act_idx_task_procdef; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_task_procdef ON public.act_ru_task USING btree (proc_def_id_);


--
-- Name: act_idx_task_procinst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_task_procinst ON public.act_ru_task USING btree (proc_inst_id_);


--
-- Name: act_idx_task_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_task_tenant_id ON public.act_ru_task USING btree (tenant_id_);


--
-- Name: act_idx_tenant_memb; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_tenant_memb ON public.act_id_tenant_member USING btree (tenant_id_);


--
-- Name: act_idx_tenant_memb_group; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_tenant_memb_group ON public.act_id_tenant_member USING btree (group_id_);


--
-- Name: act_idx_tenant_memb_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_tenant_memb_user ON public.act_id_tenant_member USING btree (user_id_);


--
-- Name: act_idx_tskass_task; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_tskass_task ON public.act_ru_identitylink USING btree (task_id_);


--
-- Name: act_idx_var_bytearray; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_var_bytearray ON public.act_ru_variable USING btree (bytearray_id_);


--
-- Name: act_idx_var_case_exe; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_var_case_exe ON public.act_ru_variable USING btree (case_execution_id_);


--
-- Name: act_idx_var_case_inst_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_var_case_inst_id ON public.act_ru_variable USING btree (case_inst_id_);


--
-- Name: act_idx_var_exe; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_var_exe ON public.act_ru_variable USING btree (execution_id_);


--
-- Name: act_idx_var_procinst; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_var_procinst ON public.act_ru_variable USING btree (proc_inst_id_);


--
-- Name: act_idx_variable_task_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_variable_task_id ON public.act_ru_variable USING btree (task_id_);


--
-- Name: act_idx_variable_task_name_type; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_variable_task_name_type ON public.act_ru_variable USING btree (task_id_, name_, type_);


--
-- Name: act_idx_variable_tenant_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX act_idx_variable_tenant_id ON public.act_ru_variable USING btree (tenant_id_);


--
-- Name: ai_agent_approval_call; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX ai_agent_approval_call ON public.ai_agent_approval USING btree (run_id, tool_call_id);


--
-- Name: ai_agent_run_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ai_agent_run_state ON public.ai_agent_run USING btree (state, lease_expires_at);


--
-- Name: ai_classification_tpl; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ai_classification_tpl ON public.ai_classification USING btree (tenant_id, template_key, template_version);


--
-- Name: ai_draft_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ai_draft_state ON public.ai_draft USING btree (tenant_id, state);


--
-- Name: ai_ocr_transcript_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ai_ocr_transcript_state ON public.ai_ocr_transcript USING btree (tenant_id, state, created_at);


--
-- Name: alarm_episode_ack_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX alarm_episode_ack_due ON public.alarm_episode USING btree (state, ack_due_at);


--
-- Name: alarm_episode_active; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX alarm_episode_active ON public.alarm_episode USING btree (tenant_id, device_id, sensor, rule_id, state);


--
-- Name: alarm_episode_tenant_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX alarm_episode_tenant_state ON public.alarm_episode USING btree (tenant_id, state);


--
-- Name: app_deployment_uq; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX app_deployment_uq ON public.app_deployment USING btree (tenant_id, app_key, version);


--
-- Name: attachment_root; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX attachment_root ON public.attachment USING btree (tenant_id, root_id);


--
-- Name: attachment_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX attachment_state ON public.attachment USING btree (state, created_at);


--
-- Name: audit_checkpoint_no; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX audit_checkpoint_no ON public.audit_checkpoint USING btree (tenant_id, checkpoint_no);


--
-- Name: audit_event_id; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX audit_event_id ON public.audit_event USING btree (event_id);


--
-- Name: audit_event_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX audit_event_time ON public.audit_event USING btree (tenant_id, occurred_at);


--
-- Name: audit_event_type; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX audit_event_type ON public.audit_event USING btree (tenant_id, event_type, occurred_at);


--
-- Name: audit_pending_chain; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX audit_pending_chain ON public.audit_pending USING btree (tenant_id, chain_id, pending_id);


--
-- Name: audit_pending_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX audit_pending_due ON public.audit_pending USING btree (recorded_at);


--
-- Name: auth_condition_type; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX auth_condition_type ON public.auth_condition USING btree (tenant_id, resource_type);


--
-- Name: auth_effective_prin; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX auth_effective_prin ON public.auth_effective USING btree (tenant_id, principal_id, resource_type);


--
-- Name: auth_effective_res; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX auth_effective_res ON public.auth_effective USING btree (tenant_id, resource_type, resource_id, principal_id, deny_flag);


--
-- Name: auth_grant_source_prin; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX auth_grant_source_prin ON public.auth_grant_source USING btree (tenant_id, principal_id, source_id);


--
-- Name: auth_grant_source_src; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX auth_grant_source_src ON public.auth_grant_source USING btree (tenant_id, source_id);


--
-- Name: auth_membership_src; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX auth_membership_src ON public.auth_membership USING btree (tenant_id, source_id);


--
-- Name: bill_unverified_consumer; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX bill_unverified_consumer ON public.bill_unverified_payment USING btree (tenant_id, ledger_id, consumer, state);


--
-- Name: bill_unverified_ref; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX bill_unverified_ref ON public.bill_unverified_payment USING btree (tenant_id, channel, payment_ref);


--
-- Name: bill_unverified_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX bill_unverified_state ON public.bill_unverified_payment USING btree (tenant_id, state, accepted_at);


--
-- Name: cf_action_meeting; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_action_meeting ON public.cf_action_item USING btree (tenant_id, meeting_id);


--
-- Name: cf_action_owner; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_action_owner ON public.cf_action_item USING btree (tenant_id, owner_seat, status);


--
-- Name: cf_agenda_meeting; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_agenda_meeting ON public.cf_agenda_item USING btree (tenant_id, meeting_id, seq);


--
-- Name: cf_case_bk; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_case_bk ON public.cf_case USING btree (tenant_id, business_key);


--
-- Name: cf_case_cmmn; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_case_cmmn ON public.cf_case USING btree (tenant_id, cmmn_case_instance_id);


--
-- Name: cf_case_link_from; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_case_link_from ON public.cf_case_link USING btree (tenant_id, from_case);


--
-- Name: cf_case_link_to; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_case_link_to ON public.cf_case_link USING btree (tenant_id, to_case);


--
-- Name: cf_case_number; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX cf_case_number ON public.cf_case USING btree (tenant_id, case_number);


--
-- Name: cf_case_party_case; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_case_party_case ON public.cf_case_party USING btree (tenant_id, case_id);


--
-- Name: cf_case_party_party; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_case_party_party ON public.cf_case_party USING btree (tenant_id, party_id);


--
-- Name: cf_case_record_case; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_case_record_case ON public.cf_case_record USING btree (tenant_id, case_id);


--
-- Name: cf_case_record_ref; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_case_record_ref ON public.cf_case_record USING btree (tenant_id, record_type, record_ref);


--
-- Name: cf_case_type_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_case_type_status ON public.cf_case USING btree (tenant_id, case_type, status, opened_at);


--
-- Name: cf_deadline_scope; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_deadline_scope ON public.cf_deadline USING btree (tenant_id, scope_type, scope_id);


--
-- Name: cf_deadline_sweep; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_deadline_sweep ON public.cf_deadline USING btree (next_check_at);


--
-- Name: cf_decision_meeting; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_decision_meeting ON public.cf_decision USING btree (tenant_id, meeting_id);


--
-- Name: cf_document_case; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_document_case ON public.cf_document USING btree (tenant_id, case_id);


--
-- Name: cf_event_scope; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_event_scope ON public.cf_event USING btree (tenant_id, scope_type, scope_id, occurred_at);


--
-- Name: cf_folder_case; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_folder_case ON public.cf_folder USING btree (tenant_id, case_id);


--
-- Name: cf_hearing_case; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_hearing_case ON public.cf_hearing USING btree (tenant_id, case_id);


--
-- Name: cf_hearing_list; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_hearing_list ON public.cf_hearing USING btree (tenant_id, forum, scheduled_at);


--
-- Name: cf_meeting_committee; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_meeting_committee ON public.cf_meeting USING btree (tenant_id, committee_id, scheduled_at);


--
-- Name: cf_member_committee; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_member_committee ON public.cf_committee_member USING btree (tenant_id, committee_id);


--
-- Name: cf_note_case; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_note_case ON public.cf_note USING btree (tenant_id, case_id, created_at);


--
-- Name: cf_notice_meeting; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_notice_meeting ON public.cf_notice USING btree (tenant_id, meeting_id);


--
-- Name: cf_party_key_p; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_party_key_p ON public.cf_party_key USING btree (tenant_id, party_id);


--
-- Name: cf_party_name; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_party_name ON public.cf_party USING btree (tenant_id, name_key);


--
-- Name: cf_reference_dup; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_reference_dup ON public.cf_reference USING btree (tenant_id, subject_key);


--
-- Name: cf_reference_move_ref; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_reference_move_ref ON public.cf_reference_move USING btree (tenant_id, reference_id);


--
-- Name: cf_reference_number; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX cf_reference_number ON public.cf_reference USING btree (tenant_id, ref_number);


--
-- Name: cf_reference_queue; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_reference_queue ON public.cf_reference USING btree (tenant_id, ref_kind, status, due_at);


--
-- Name: cf_reference_seat; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cf_reference_seat ON public.cf_reference USING btree (tenant_id, assigned_seat, status);


--
-- Name: cfg_change_profile; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cfg_change_profile ON public.cfg_change USING btree (profile_id, change_id);


--
-- Name: cfg_master_list; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cfg_master_list ON public.cfg_master_code USING btree (scope_id, scheme_id, segment_id);


--
-- Name: cfg_profile_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cfg_profile_status ON public.cfg_profile USING btree (profile_id, status);


--
-- Name: ch_conversation_case; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ch_conversation_case ON public.ch_conversation USING btree (tenant_id, case_ref);


--
-- Name: ch_inbound_seen_media; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ch_inbound_seen_media ON public.ch_inbound_seen USING btree (media_state, media_next_at);


--
-- Name: ch_message_client; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX ch_message_client ON public.ch_message USING btree (conversation_id, sender, client_key);


--
-- Name: ch_message_conv; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ch_message_conv ON public.ch_message USING btree (conversation_id, created_at);


--
-- Name: ch_message_gram_lookup; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ch_message_gram_lookup ON public.ch_message_gram USING btree (tenant_id, gram, message_id);


--
-- Name: cmp_audit_evidence_k; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_audit_evidence_k ON public.cmp_audit_evidence USING btree (tenant_id, kind, completed_at);


--
-- Name: cmp_breach_plan_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_breach_plan_due ON public.cmp_breach_plan USING btree (tenant_id, status, due_at);


--
-- Name: cmp_consent_artefact; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_consent_artefact ON public.cmp_consent USING btree (tenant_id, consent_manager_id, cm_artefact_id);


--
-- Name: cmp_consent_principal; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_consent_principal ON public.cmp_consent USING btree (tenant_id, principal_ref);


--
-- Name: cmp_consent_purpose_p; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_consent_purpose_p ON public.cmp_consent_purpose USING btree (tenant_id, principal_ref, purpose_code, status);


--
-- Name: cmp_contact_role; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_contact_role ON public.cmp_contact USING btree (tenant_id, role, valid_to);


--
-- Name: cmp_disclosure_p; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_disclosure_p ON public.cmp_disclosure USING btree (tenant_id, principal_ref);


--
-- Name: cmp_guardian_p; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_guardian_p ON public.cmp_guardian_verification USING btree (tenant_id, principal_ref);


--
-- Name: cmp_incident_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_incident_due ON public.cmp_incident USING btree (tenant_id, status, due_at);


--
-- Name: cmp_log_segment_to; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_log_segment_to ON public.cmp_log_segment USING btree (tenant_id, to_ts);


--
-- Name: cmp_national_id_lookup; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX cmp_national_id_lookup ON public.cmp_national_id_vault USING btree (tenant_id, id_type, lookup_hash);


--
-- Name: cmp_nomination_p; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_nomination_p ON public.cmp_nomination USING btree (tenant_id, principal_ref);


--
-- Name: cmp_notice_delivery_p; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_notice_delivery_p ON public.cmp_notice_delivery USING btree (tenant_id, principal_ref, kind);


--
-- Name: cmp_otp_client; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_otp_client ON public.cmp_otp_challenge USING btree (tenant_id, client_hash, issued_at);


--
-- Name: cmp_otp_identifier; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_otp_identifier ON public.cmp_otp_challenge USING btree (tenant_id, identifier_hash, status);


--
-- Name: cmp_restriction_p; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_restriction_p ON public.cmp_restriction USING btree (tenant_id, principal_ref, active);


--
-- Name: cmp_retention_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_retention_due ON public.cmp_retention_item USING btree (tenant_id, state, erase_due_at);


--
-- Name: cmp_retention_p; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_retention_p ON public.cmp_retention_item USING btree (tenant_id, principal_ref);


--
-- Name: cmp_retention_root; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_retention_root ON public.cmp_retention_item USING btree (tenant_id, root_id, purpose_code);


--
-- Name: cmp_rights_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_rights_due ON public.cmp_rights_request USING btree (tenant_id, closed_at, due_at);


--
-- Name: cmp_rights_p; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cmp_rights_p ON public.cmp_rights_request USING btree (tenant_id, principal_ref);


--
-- Name: connector_call_delivery; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX connector_call_delivery ON public.connector_call USING btree (connector_id, last_result, updated_at);


--
-- Name: connector_call_root; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX connector_call_root ON public.connector_call USING btree (tenant_id, root_id);


--
-- Name: content_item_scope; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX content_item_scope ON public.content_item USING btree (tenant_id, scope_type, scope_id);


--
-- Name: debug_breakpoint_instance; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX debug_breakpoint_instance ON public.debug_breakpoint USING btree (tenant_id, process_instance_id);


--
-- Name: env_binding_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX env_binding_state ON public.env_binding USING btree (tenant_id, env, state);


--
-- Name: evt_log_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX evt_log_key ON public.evt_log USING btree (tenant_id, event_key, created_at);


--
-- Name: exclusive_lease_holder; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX exclusive_lease_holder ON public.exclusive_lease USING btree (holder_task_id);


--
-- Name: exec_job_slot_owner; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX exec_job_slot_owner ON public.exec_job_slot USING btree (owner_partition, owner_epoch);


--
-- Name: exec_job_slot_slot; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX exec_job_slot_slot ON public.exec_job_slot USING btree (slot);


--
-- Name: exec_resize_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX exec_resize_state ON public.exec_resize USING btree (cluster_id, state);


--
-- Name: exec_slot_partition; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX exec_slot_partition ON public.exec_slot USING btree (partition_id, state, slot);


--
-- Name: fld_assign_assignee; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_assign_assignee ON public.fld_assignment USING btree (tenant_id, assignee, status);


--
-- Name: fld_assign_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_assign_due ON public.fld_assignment USING btree (tenant_id, status, due_at);


--
-- Name: fld_assign_target; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_assign_target ON public.fld_assignment USING btree (tenant_id, target_ref, created_at);


--
-- Name: fld_change_principal; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_change_principal ON public.fld_change USING btree (tenant_id, principal_id, change_seq);


--
-- Name: fld_conflict_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_conflict_status ON public.fld_conflict USING btree (tenant_id, status, created_at);


--
-- Name: fld_device_principal; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_device_principal ON public.fld_device USING btree (tenant_id, principal_id);


--
-- Name: fld_evidence_assign; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_evidence_assign ON public.fld_evidence USING btree (tenant_id, assignment_id);


--
-- Name: fld_evidence_hash; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_evidence_hash ON public.fld_evidence USING btree (tenant_id, sha256);


--
-- Name: fld_finding_assign; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_finding_assign ON public.fld_finding USING btree (tenant_id, assignment_id);


--
-- Name: fld_job_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_job_status ON public.fld_job USING btree (tenant_id, status, created_at);


--
-- Name: fld_offer_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_offer_due ON public.fld_offer USING btree (tenant_id, status, expires_at);


--
-- Name: fld_offer_job; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_offer_job ON public.fld_offer USING btree (tenant_id, job_id, status);


--
-- Name: fld_packet_assign; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_packet_assign ON public.fld_packet USING btree (tenant_id, assignment_id);


--
-- Name: fld_packet_device; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_packet_device ON public.fld_packet USING btree (tenant_id, device_id, device_seq);


--
-- Name: fld_schedule_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_schedule_due ON public.fld_schedule USING btree (tenant_id, active, next_run_at);


--
-- Name: fld_trip_unit; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_trip_unit ON public.fld_trip USING btree (tenant_id, unit_id, started_at);


--
-- Name: fld_unit_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fld_unit_status ON public.fld_unit USING btree (tenant_id, status);


--
-- Name: form_draft_expiry; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX form_draft_expiry ON public.form_draft USING btree (expires_at);


--
-- Name: form_draft_task; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX form_draft_task ON public.form_draft USING btree (tenant_id, task_id);


--
-- Name: form_sub_root; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX form_sub_root ON public.form_submission USING btree (tenant_id, root_id);


--
-- Name: form_sub_task; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX form_sub_task ON public.form_submission USING btree (task_id);


--
-- Name: geo_cell_feature; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX geo_cell_feature ON public.geo_feature_cell USING btree (tenant_id, feature_id);


--
-- Name: geo_feature_bbox; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX geo_feature_bbox ON public.geo_feature USING btree (tenant_id, layer_code, min_lat_e7, max_lat_e7, min_lon_e7, max_lon_e7);


--
-- Name: geo_feature_code; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX geo_feature_code ON public.geo_feature USING btree (tenant_id, layer_code, code, active);


--
-- Name: geo_feature_gh; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX geo_feature_gh ON public.geo_feature USING btree (tenant_id, layer_code, geohash);


--
-- Name: geo_feature_level; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX geo_feature_level ON public.geo_feature USING btree (tenant_id, layer_code, level_code, active);


--
-- Name: geo_feature_org; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX geo_feature_org ON public.geo_feature USING btree (tenant_id, org_unit_ref);


--
-- Name: geo_feature_parent; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX geo_feature_parent ON public.geo_feature USING btree (tenant_id, layer_code, parent_id);


--
-- Name: geo_fence_feature; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX geo_fence_feature ON public.geo_fence USING btree (tenant_id, feature_ref);


--
-- Name: geo_obj_centroid; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX geo_obj_centroid ON public.geo_object_geometry USING btree (tenant_id, object_type, centroid_lat_e7, centroid_lon_e7);


--
-- Name: geo_obj_gh; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX geo_obj_gh ON public.geo_object_geometry USING btree (tenant_id, object_type, geohash);


--
-- Name: grant_assignment_role; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX grant_assignment_role ON public.grant_assignment USING btree (tenant_id, role_key);


--
-- Name: grant_assignment_subject; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX grant_assignment_subject ON public.grant_assignment USING btree (tenant_id, subject_type, subject_id);


--
-- Name: hrm_act_open; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX hrm_act_open ON public.hrm_activity_instance USING btree (process_instance_id, state);


--
-- Name: hrm_pi_query; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX hrm_pi_query ON public.hrm_process_instance USING btree (tenant_id, scope_type, definition_key, start_time);


--
-- Name: hrm_task_query; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX hrm_task_query ON public.hrm_task USING btree (tenant_id, process_instance_id, task_def_key);


--
-- Name: idempotency_expiry; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idempotency_expiry ON public.idempotency_record USING btree (key_expires_at);


--
-- Name: idempotency_resource; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idempotency_resource ON public.idempotency_record USING btree (tenant_id, resource_ref);


--
-- Name: inbox_correlation; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX inbox_correlation ON public.inbox USING btree (tenant_id, correlation_key);


--
-- Name: inbox_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX inbox_due ON public.inbox USING btree (state, next_attempt_at);


--
-- Name: instance_link_root; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX instance_link_root ON public.instance_link USING btree (tenant_id, root_type, root_id);


--
-- Name: instance_link_tgt; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX instance_link_tgt ON public.instance_link USING btree (tenant_id, target_type, target_id);


--
-- Name: instance_link_uq; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX instance_link_uq ON public.instance_link USING btree (tenant_id, link_type, source_type, source_id, target_type, target_id);


--
-- Name: integration_dead_letter_open; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX integration_dead_letter_open ON public.integration_dead_letter USING btree (tenant_id, state);


--
-- Name: integration_dead_letter_ref; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX integration_dead_letter_ref ON public.integration_dead_letter USING btree (kind, ref_id);


--
-- Name: integration_dsc_certificate_id; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX integration_dsc_certificate_id ON public.integration_dsc_certificate USING btree (tenant_id, enrolment_id);


--
-- Name: integration_dsc_certificate_principal; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX integration_dsc_certificate_principal ON public.integration_dsc_certificate USING btree (tenant_id, principal_id);


--
-- Name: integration_dsc_certificate_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX integration_dsc_certificate_status ON public.integration_dsc_certificate USING btree (tenant_id, status);


--
-- Name: integration_dsc_prepared_expiry; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX integration_dsc_prepared_expiry ON public.integration_dsc_prepared USING btree (expires_at);


--
-- Name: integration_dsc_prepared_task; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX integration_dsc_prepared_task ON public.integration_dsc_prepared USING btree (tenant_id, task_id);


--
-- Name: ldg_accounting_export; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ldg_accounting_export ON public.ldg_accounting USING btree (tenant_id, exported_at);


--
-- Name: ldg_balance_find; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ldg_balance_find ON public.ldg_balance USING btree (tenant_id, ledger_id, period, stage, line_code);


--
-- Name: ldg_balance_holder; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ldg_balance_holder ON public.ldg_balance USING btree (tenant_id, ledger_id, holder);


--
-- Name: ldg_hold_account; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ldg_hold_account ON public.ldg_hold USING btree (account_id, held_at);


--
-- Name: notification_delivery_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX notification_delivery_due ON public.notification_delivery USING btree (state_rank, next_lookup_at);


--
-- Name: notification_delivery_message; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX notification_delivery_message ON public.notification_delivery USING btree (tenant_id, message_id);


--
-- Name: onb_run_tenant; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX onb_run_tenant ON public.onb_run USING btree (tenant_id, updated_ms);


--
-- Name: operation_ledger_activity; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX operation_ledger_activity ON public.operation_ledger USING btree (activity_instance_id, state);


--
-- Name: operation_ledger_root; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX operation_ledger_root ON public.operation_ledger USING btree (tenant_id, root_id);


--
-- Name: operation_ledger_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX operation_ledger_state ON public.operation_ledger USING btree (tenant_id, state);


--
-- Name: operation_ledger_work; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX operation_ledger_work ON public.operation_ledger USING btree (engine_work_id);


--
-- Name: ops_bulk_job_tenant; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ops_bulk_job_tenant ON public.ops_bulk_job USING btree (tenant_id, state, created_at);


--
-- Name: ops_bulk_row_claim; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ops_bulk_row_claim ON public.ops_bulk_row USING btree (state, job_id, chunk_seq, row_seq);


--
-- Name: ops_bulk_row_job_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ops_bulk_row_job_state ON public.ops_bulk_row USING btree (job_id, state);


--
-- Name: ops_fmig_item_source; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ops_fmig_item_source ON public.ops_fmig_item USING btree (source_instance_id, status);


--
-- Name: ops_fmig_item_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ops_fmig_item_status ON public.ops_fmig_item USING btree (run_id, status);


--
-- Name: ops_fmig_item_target; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ops_fmig_item_target ON public.ops_fmig_item USING btree (target_instance_id);


--
-- Name: ops_fmig_run_tenant; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ops_fmig_run_tenant ON public.ops_fmig_run USING btree (tenant_id, state);


--
-- Name: ops_retention_run_tenant; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ops_retention_run_tenant ON public.ops_retention_run USING btree (tenant_id, executed_at);


--
-- Name: ops_utc_cell_run; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ops_utc_cell_run ON public.ops_utc_cell USING btree (run_id, status, key_hash);


--
-- Name: ops_utc_run_table; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ops_utc_run_table ON public.ops_utc_run USING btree (table_name, state);


--
-- Name: outbox_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX outbox_created ON public.outbox USING btree (created_at);


--
-- Name: outbox_delivery_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX outbox_delivery_due ON public.outbox_delivery USING btree (state, next_attempt_at);


--
-- Name: outbox_delivery_line; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX outbox_delivery_line ON public.outbox_delivery USING btree (tenant_id, root_id, destination, root_seq);


--
-- Name: outbox_event_id; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX outbox_event_id ON public.outbox USING btree (event_id);


--
-- Name: outbox_root_seq; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX outbox_root_seq ON public.outbox USING btree (tenant_id, root_id, root_seq);


--
-- Name: pack_batch_item_outcome; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX pack_batch_item_outcome ON public.pack_batch_item USING btree (tenant_id, batch_id, batch_round, outcome);


--
-- Name: pack_operation_ledger; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX pack_operation_ledger ON public.pack_operation USING btree (ledger_operation_id);


--
-- Name: package_version_hash; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX package_version_hash ON public.package_version USING btree (tenant_id, package_hash);


--
-- Name: package_version_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX package_version_id ON public.package_version USING btree (tenant_id, package_id);


--
-- Name: pg_achievement_node; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX pg_achievement_node ON public.pg_achievement USING btree (tenant_id, org_unit, period_id);


--
-- Name: pg_alert_dedup; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX pg_alert_dedup ON public.pg_alert USING btree (tenant_id, dedup_key);


--
-- Name: pg_alert_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX pg_alert_state ON public.pg_alert USING btree (tenant_id, state, kind, created_at);


--
-- Name: pg_milestone_prog; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX pg_milestone_prog ON public.pg_milestone USING btree (tenant_id, programme_id, seq);


--
-- Name: pg_period_range; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX pg_period_range ON public.pg_period USING btree (tenant_id, frequency, starts_on);


--
-- Name: pg_programme_code; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX pg_programme_code ON public.pg_programme USING btree (tenant_id, code);


--
-- Name: pg_programme_parent; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX pg_programme_parent ON public.pg_programme USING btree (tenant_id, parent_id);


--
-- Name: pg_return_office; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX pg_return_office ON public.pg_return USING btree (tenant_id, return_key, period_id, org_unit);


--
-- Name: pg_return_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX pg_return_state ON public.pg_return USING btree (tenant_id, state, due_on);


--
-- Name: pg_target_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX pg_target_key ON public.pg_target USING btree (tenant_id, programme_id, indicator_key, period_id, org_unit, state);


--
-- Name: pg_target_parent; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX pg_target_parent ON public.pg_target USING btree (tenant_id, parent_target_id);


--
-- Name: pipeline_run_history; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX pipeline_run_history ON public.pipeline_run USING btree (tenant_id, pipeline_id, created_at);


--
-- Name: pipeline_run_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX pipeline_run_state ON public.pipeline_run USING btree (state, created_at);


--
-- Name: port_batch_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX port_batch_state ON public.port_batch USING btree (tenant_id, state, created_at);


--
-- Name: port_case_ext_task_case; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX port_case_ext_task_case ON public.port_case_ext_task USING btree (tenant_id, case_inst_id);


--
-- Name: port_case_ext_task_exec; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX port_case_ext_task_exec ON public.port_case_ext_task USING btree (case_exec_id);


--
-- Name: port_case_ext_task_fetch; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX port_case_ext_task_fetch ON public.port_case_ext_task USING btree (topic, lock_exp_time);


--
-- Name: port_case_file_item_tenant; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX port_case_file_item_tenant ON public.port_case_file_item USING btree (tenant_id, case_inst_id);


--
-- Name: port_case_migration_case; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX port_case_migration_case ON public.port_case_migration USING btree (tenant_id, case_inst_id);


--
-- Name: process_cont_chain; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX process_cont_chain ON public.process_continuation USING btree (tenant_id, chain_root_id, generation);


--
-- Name: process_cont_pred; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX process_cont_pred ON public.process_continuation USING btree (predecessor_id);


--
-- Name: process_cont_succ; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX process_cont_succ ON public.process_continuation USING btree (successor_id);


--
-- Name: process_trace_root; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX process_trace_root ON public.process_trace USING btree (root_process_instance_id);


--
-- Name: reconciliation_op; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reconciliation_op ON public.reconciliation_item USING btree (operation_id);


--
-- Name: reconciliation_open; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reconciliation_open ON public.reconciliation_item USING btree (tenant_id, state, kind);


--
-- Name: reg_asset_class_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_asset_class_idx ON public.reg_asset USING btree (tenant_id, class_key);


--
-- Name: reg_asset_move_asset; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_asset_move_asset ON public.reg_asset_movement USING btree (tenant_id, asset_id);


--
-- Name: reg_asset_parent; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_asset_parent ON public.reg_asset USING btree (tenant_id, parent_asset_id);


--
-- Name: reg_asset_tag; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX reg_asset_tag ON public.reg_asset USING btree (tenant_id, asset_tag);


--
-- Name: reg_custody_container; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_custody_container ON public.reg_custody_item USING btree (tenant_id, container_id);


--
-- Name: reg_custody_custodian; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_custody_custodian ON public.reg_custody_item USING btree (tenant_id, custodian_ref);


--
-- Name: reg_custody_event_seq; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX reg_custody_event_seq ON public.reg_custody_event USING btree (tenant_id, item_id, seq);


--
-- Name: reg_custody_label; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX reg_custody_label ON public.reg_custody_item USING btree (tenant_id, label);


--
-- Name: reg_custody_transfer_item; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_custody_transfer_item ON public.reg_custody_transfer USING btree (tenant_id, item_id, status);


--
-- Name: reg_disposal_item; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_disposal_item ON public.reg_disposal_order USING btree (tenant_id, item_id);


--
-- Name: reg_maint_plan_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_maint_plan_due ON public.reg_maint_plan USING btree (tenant_id, status, next_due_at);


--
-- Name: reg_maint_plan_key; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX reg_maint_plan_key ON public.reg_maint_plan USING btree (tenant_id, asset_id, plan_key);


--
-- Name: reg_match_pair; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX reg_match_pair ON public.reg_match_candidate USING btree (tenant_id, party_a, party_b);


--
-- Name: reg_match_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_match_status ON public.reg_match_candidate USING btree (tenant_id, status);


--
-- Name: reg_merge_merged; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_merge_merged ON public.reg_merge_event USING btree (tenant_id, merged_id);


--
-- Name: reg_merge_survivor; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_merge_survivor ON public.reg_merge_event USING btree (tenant_id, survivor_id);


--
-- Name: reg_meter_key; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX reg_meter_key ON public.reg_meter USING btree (tenant_id, asset_id, meter_type);


--
-- Name: reg_meter_reading_meter; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_meter_reading_meter ON public.reg_meter_reading USING btree (tenant_id, meter_id, read_at);


--
-- Name: reg_number_alloc_fmt; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX reg_number_alloc_fmt ON public.reg_number_allocation USING btree (tenant_id, series_key, formatted);


--
-- Name: reg_object_holder; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_object_holder ON public.reg_object USING btree (tenant_id, holder_party_id);


--
-- Name: reg_object_number; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_object_number ON public.reg_object USING btree (tenant_id, object_number);


--
-- Name: reg_object_parent; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_object_parent ON public.reg_object USING btree (tenant_id, parent_id);


--
-- Name: reg_object_renewal; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_object_renewal ON public.reg_object USING btree (tenant_id, renewal_due_at);


--
-- Name: reg_object_type_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_object_type_state ON public.reg_object USING btree (tenant_id, type_key, state);


--
-- Name: reg_object_valid_to; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_object_valid_to ON public.reg_object USING btree (tenant_id, valid_to);


--
-- Name: reg_party_addr_party; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_party_addr_party ON public.reg_party_address USING btree (tenant_id, party_id);


--
-- Name: reg_party_block_party; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_party_block_party ON public.reg_party_block USING btree (tenant_id, party_id);


--
-- Name: reg_party_id_party; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_party_id_party ON public.reg_party_identifier USING btree (tenant_id, party_id);


--
-- Name: reg_party_id_value; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_party_id_value ON public.reg_party_identifier USING btree (tenant_id, id_type, value_hash);


--
-- Name: reg_party_rel_from; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_party_rel_from ON public.reg_party_relationship USING btree (tenant_id, from_party);


--
-- Name: reg_party_rel_to; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_party_rel_to ON public.reg_party_relationship USING btree (tenant_id, to_party);


--
-- Name: reg_party_snapshot_ref; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_party_snapshot_ref ON public.reg_party_snapshot USING btree (tenant_id, reference);


--
-- Name: reg_party_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_party_status ON public.reg_party USING btree (tenant_id, status);


--
-- Name: reg_register_book_key; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX reg_register_book_key ON public.reg_register_book USING btree (tenant_id, register_key, scope_key, period_key);


--
-- Name: reg_register_entry_ref; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_register_entry_ref ON public.reg_register_entry USING btree (tenant_id, ref_type, ref_id);


--
-- Name: reg_verification_target; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_verification_target ON public.reg_verification USING btree (tenant_id, target_id);


--
-- Name: reg_work_order_asset; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reg_work_order_asset ON public.reg_work_order USING btree (tenant_id, asset_id, state);


--
-- Name: reg_work_order_gen; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX reg_work_order_gen ON public.reg_work_order USING btree (tenant_id, gen_key);


--
-- Name: res_allotment_holder; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_allotment_holder ON public.res_allotment USING btree (tenant_id, holder_id, state);


--
-- Name: res_allotment_ref; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX res_allotment_ref ON public.res_allotment USING btree (tenant_id, allotment_ref);


--
-- Name: res_allotment_res; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_allotment_res ON public.res_allotment USING btree (tenant_id, resource_id, state, valid_from);


--
-- Name: res_blackout_cal; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_blackout_cal ON public.res_blackout USING btree (tenant_id, calendar_id, starts_at);


--
-- Name: res_blackout_res; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_blackout_res ON public.res_blackout USING btree (tenant_id, resource_id, starts_at);


--
-- Name: res_booking_hold; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_booking_hold ON public.res_booking USING btree (tenant_id, state, hold_expires_at);


--
-- Name: res_booking_rec; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_booking_rec ON public.res_booking USING btree (tenant_id, recurrence_id);


--
-- Name: res_booking_ref; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX res_booking_ref ON public.res_booking USING btree (tenant_id, booking_ref);


--
-- Name: res_booking_req; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_booking_req ON public.res_booking USING btree (tenant_id, requester_id, starts_at);


--
-- Name: res_booking_res; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_booking_res ON public.res_booking USING btree (tenant_id, resource_id, starts_at);


--
-- Name: res_call_event_sp; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_call_event_sp ON public.res_call_event USING btree (tenant_id, service_point_id, event_id);


--
-- Name: res_claim_booking; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_claim_booking ON public.res_claim USING btree (tenant_id, booking_id);


--
-- Name: res_counter_sp; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_counter_sp ON public.res_counter USING btree (tenant_id, service_point_id);


--
-- Name: res_coverage_period; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_coverage_period ON public.res_coverage_demand USING btree (tenant_id, period_id);


--
-- Name: res_event_entity; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_event_entity ON public.res_event USING btree (tenant_id, entity_type, entity_id, event_id);


--
-- Name: res_person_claim_a; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_person_claim_a ON public.res_person_claim USING btree (tenant_id, assignment_id);


--
-- Name: res_resource_attr_v; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_resource_attr_v ON public.res_resource_attr USING btree (tenant_id, attr_name, attr_value);


--
-- Name: res_resource_code; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX res_resource_code ON public.res_resource USING btree (tenant_id, type_id, code);


--
-- Name: res_resource_loc; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_resource_loc ON public.res_resource USING btree (tenant_id, location_id, type_id);


--
-- Name: res_resource_parent; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_resource_parent ON public.res_resource USING btree (tenant_id, parent_id);


--
-- Name: res_resource_path; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_resource_path ON public.res_resource USING btree (tenant_id, tree_path);


--
-- Name: res_resource_unit; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_resource_unit ON public.res_resource USING btree (tenant_id, org_unit_id, type_id);


--
-- Name: res_roster_assign_d; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_roster_assign_d ON public.res_roster_assignment USING btree (tenant_id, period_id, duty_day, shift_id);


--
-- Name: res_roster_assign_p; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_roster_assign_p ON public.res_roster_assignment USING btree (tenant_id, person_id, starts_at);


--
-- Name: res_roster_assign_u; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX res_roster_assign_u ON public.res_roster_assignment USING btree (tenant_id, period_id, person_id, duty_day, shift_id);


--
-- Name: res_shift_code; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX res_shift_code ON public.res_shift_template USING btree (tenant_id, code);


--
-- Name: res_slot_template_res; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_slot_template_res ON public.res_slot_template USING btree (tenant_id, resource_id);


--
-- Name: res_swap_assign; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_swap_assign ON public.res_swap_request USING btree (tenant_id, assignment_id, state);


--
-- Name: res_token_counter; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_token_counter ON public.res_token USING btree (tenant_id, counter_id, state);


--
-- Name: res_token_no; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX res_token_no ON public.res_token USING btree (tenant_id, service_point_id, day_key, display_no);


--
-- Name: res_token_wait; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_token_wait ON public.res_token USING btree (tenant_id, service_point_id, state, priority_level, queued_at);


--
-- Name: res_waitlist_q; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_waitlist_q ON public.res_waitlist USING btree (tenant_id, scope_key, state, priority_score, created_at);


--
-- Name: res_waitlist_req; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX res_waitlist_req ON public.res_waitlist USING btree (tenant_id, requester_id, state);


--
-- Name: rest_blob_owner; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX rest_blob_owner ON public.rest_blob USING btree (tenant_id, kind, owner_ref);


--
-- Name: rest_document_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX rest_document_key ON public.rest_document USING btree (tenant_id, kind, doc_key);


--
-- Name: rest_document_owner; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX rest_document_owner ON public.rest_document USING btree (tenant_id, kind, owner_id);


--
-- Name: rest_document_ref; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX rest_document_ref ON public.rest_document USING btree (tenant_id, kind, ref_id);


--
-- Name: rest_document_state; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX rest_document_state ON public.rest_document USING btree (tenant_id, kind, state);


--
-- Name: sangam_feel_binding_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sangam_feel_binding_key ON public.sangam_feel_binding USING btree (definition_key, definition_kind);


--
-- Name: sangam_incident_open; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sangam_incident_open ON public.sangam_engine_incident USING btree (tenant_id, state, incident_type);


--
-- Name: sangam_lease_expiry; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sangam_lease_expiry ON public.sangam_lease USING btree (state, expires_at_ms);


--
-- Name: sangam_lease_op; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sangam_lease_op ON public.sangam_lease USING btree (operation_id);


--
-- Name: sangam_lease_root; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sangam_lease_root ON public.sangam_lease USING btree (root_id);


--
-- Name: sec_api_token_owner; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sec_api_token_owner ON public.sec_api_token USING btree (tenant_id, owner_person_id);


--
-- Name: sec_approval_case; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sec_approval_case ON public.sec_approval USING btree (tenant_id, case_id, status);


--
-- Name: sec_break_glass_review; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sec_break_glass_review ON public.sec_break_glass USING btree (tenant_id, review_status);


--
-- Name: sec_break_glass_token; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sec_break_glass_token ON public.sec_break_glass USING btree (token_id);


--
-- Name: sec_case_actor_p; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sec_case_actor_p ON public.sec_case_actor USING btree (tenant_id, person_id);


--
-- Name: sec_client_jti_expiry; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sec_client_jti_expiry ON public.sec_client_jti USING btree (expires_at);


--
-- Name: sec_group_member_p; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sec_group_member_p ON public.sec_group_member USING btree (tenant_id, person_id);


--
-- Name: sec_leave_person; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sec_leave_person ON public.sec_leave USING btree (tenant_id, person_id, valid_from);


--
-- Name: sec_org_unit_parent_p; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sec_org_unit_parent_p ON public.sec_org_unit_parent USING btree (tenant_id, parent_id);


--
-- Name: sec_person_subject; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX sec_person_subject ON public.sec_person USING btree (tenant_id, external_subject);


--
-- Name: sec_posting_person; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sec_posting_person ON public.sec_posting USING btree (tenant_id, person_id, valid_from);


--
-- Name: sec_posting_seat; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sec_posting_seat ON public.sec_posting USING btree (tenant_id, seat_id, valid_from);


--
-- Name: sec_role_binding_role; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sec_role_binding_role ON public.sec_role_binding USING btree (tenant_id, role_id);


--
-- Name: sec_scim_ext; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX sec_scim_ext ON public.sec_scim_resource USING btree (tenant_id, resource_type, external_key);


--
-- Name: sec_scim_name; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX sec_scim_name ON public.sec_scim_resource USING btree (tenant_id, resource_type, name_key);


--
-- Name: sec_scim_person; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX sec_scim_person ON public.sec_scim_resource USING btree (tenant_id, resource_type, person_id);


--
-- Name: sec_seat_placement_u; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sec_seat_placement_u ON public.sec_seat_placement USING btree (tenant_id, unit_id);


--
-- Name: sec_sod_exception_case; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sec_sod_exception_case ON public.sec_sod_exception USING btree (tenant_id, case_id, person_id, duty);


--
-- Name: sec_tenant_key_id; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX sec_tenant_key_id ON public.sec_tenant_key USING btree (tenant_id, key_id);


--
-- Name: sla_instance_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sla_instance_due ON public.sla_instance USING btree (state, due_at);


--
-- Name: sla_instance_stats; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX sla_instance_stats ON public.sla_instance USING btree (tenant_id, definition_key, sla_key, started_at);


--
-- Name: team_task_filter_name; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX team_task_filter_name ON public.team_task_filter USING btree (tenant_id, name);


--
-- Name: tombstone_expiry; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX tombstone_expiry ON public.tombstone USING btree (expires_at);


--
-- Name: tombstone_task; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX tombstone_task ON public.tombstone USING btree (task_id, state);


--
-- Name: work_step_op_seq; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX work_step_op_seq ON public.work_step USING btree (operation_id, step_seq);


--
-- Name: work_step_work; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX work_step_work ON public.work_step USING btree (tenant_id, work_id);


--
-- Name: act_ru_identitylink act_fk_athrz_procedef; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_identitylink
    ADD CONSTRAINT act_fk_athrz_procedef FOREIGN KEY (proc_def_id_) REFERENCES public.act_re_procdef(id_);


--
-- Name: act_ru_batch act_fk_batch_job_def; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_batch
    ADD CONSTRAINT act_fk_batch_job_def FOREIGN KEY (batch_job_def_id_) REFERENCES public.act_ru_jobdef(id_);


--
-- Name: act_ru_batch act_fk_batch_monitor_job_def; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_batch
    ADD CONSTRAINT act_fk_batch_monitor_job_def FOREIGN KEY (monitor_job_def_id_) REFERENCES public.act_ru_jobdef(id_);


--
-- Name: act_ru_batch act_fk_batch_seed_job_def; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_batch
    ADD CONSTRAINT act_fk_batch_seed_job_def FOREIGN KEY (seed_job_def_id_) REFERENCES public.act_ru_jobdef(id_);


--
-- Name: act_ge_bytearray act_fk_bytearr_depl; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ge_bytearray
    ADD CONSTRAINT act_fk_bytearr_depl FOREIGN KEY (deployment_id_) REFERENCES public.act_re_deployment(id_);


--
-- Name: act_ru_case_execution act_fk_case_exe_case_def; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_case_execution
    ADD CONSTRAINT act_fk_case_exe_case_def FOREIGN KEY (case_def_id_) REFERENCES public.act_re_case_def(id_);


--
-- Name: act_ru_case_execution act_fk_case_exe_case_inst; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_case_execution
    ADD CONSTRAINT act_fk_case_exe_case_inst FOREIGN KEY (case_inst_id_) REFERENCES public.act_ru_case_execution(id_);


--
-- Name: act_ru_case_execution act_fk_case_exe_parent; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_case_execution
    ADD CONSTRAINT act_fk_case_exe_parent FOREIGN KEY (parent_id_) REFERENCES public.act_ru_case_execution(id_);


--
-- Name: act_ru_case_sentry_part act_fk_case_sentry_case_exec; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_case_sentry_part
    ADD CONSTRAINT act_fk_case_sentry_case_exec FOREIGN KEY (case_exec_id_) REFERENCES public.act_ru_case_execution(id_);


--
-- Name: act_ru_case_sentry_part act_fk_case_sentry_case_inst; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_case_sentry_part
    ADD CONSTRAINT act_fk_case_sentry_case_inst FOREIGN KEY (case_inst_id_) REFERENCES public.act_ru_case_execution(id_);


--
-- Name: act_re_decision_def act_fk_dec_req; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_re_decision_def
    ADD CONSTRAINT act_fk_dec_req FOREIGN KEY (dec_req_id_) REFERENCES public.act_re_decision_req_def(id_);


--
-- Name: act_ru_event_subscr act_fk_event_exec; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_event_subscr
    ADD CONSTRAINT act_fk_event_exec FOREIGN KEY (execution_id_) REFERENCES public.act_ru_execution(id_);


--
-- Name: act_ru_execution act_fk_exe_parent; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_execution
    ADD CONSTRAINT act_fk_exe_parent FOREIGN KEY (parent_id_) REFERENCES public.act_ru_execution(id_);


--
-- Name: act_ru_execution act_fk_exe_procdef; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_execution
    ADD CONSTRAINT act_fk_exe_procdef FOREIGN KEY (proc_def_id_) REFERENCES public.act_re_procdef(id_);


--
-- Name: act_ru_execution act_fk_exe_procinst; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_execution
    ADD CONSTRAINT act_fk_exe_procinst FOREIGN KEY (proc_inst_id_) REFERENCES public.act_ru_execution(id_);


--
-- Name: act_ru_execution act_fk_exe_super; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_execution
    ADD CONSTRAINT act_fk_exe_super FOREIGN KEY (super_exec_) REFERENCES public.act_ru_execution(id_);


--
-- Name: act_ru_ext_task act_fk_ext_task_error_details; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_ext_task
    ADD CONSTRAINT act_fk_ext_task_error_details FOREIGN KEY (error_details_id_) REFERENCES public.act_ge_bytearray(id_);


--
-- Name: act_ru_ext_task act_fk_ext_task_exe; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_ext_task
    ADD CONSTRAINT act_fk_ext_task_exe FOREIGN KEY (execution_id_) REFERENCES public.act_ru_execution(id_);


--
-- Name: act_ru_incident act_fk_inc_cause; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_incident
    ADD CONSTRAINT act_fk_inc_cause FOREIGN KEY (cause_incident_id_) REFERENCES public.act_ru_incident(id_);


--
-- Name: act_ru_incident act_fk_inc_exe; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_incident
    ADD CONSTRAINT act_fk_inc_exe FOREIGN KEY (execution_id_) REFERENCES public.act_ru_execution(id_);


--
-- Name: act_ru_incident act_fk_inc_job_def; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_incident
    ADD CONSTRAINT act_fk_inc_job_def FOREIGN KEY (job_def_id_) REFERENCES public.act_ru_jobdef(id_);


--
-- Name: act_ru_incident act_fk_inc_procdef; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_incident
    ADD CONSTRAINT act_fk_inc_procdef FOREIGN KEY (proc_def_id_) REFERENCES public.act_re_procdef(id_);


--
-- Name: act_ru_incident act_fk_inc_procinst; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_incident
    ADD CONSTRAINT act_fk_inc_procinst FOREIGN KEY (proc_inst_id_) REFERENCES public.act_ru_execution(id_);


--
-- Name: act_ru_incident act_fk_inc_rcause; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_incident
    ADD CONSTRAINT act_fk_inc_rcause FOREIGN KEY (root_cause_incident_id_) REFERENCES public.act_ru_incident(id_);


--
-- Name: act_ru_job act_fk_job_exception; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_job
    ADD CONSTRAINT act_fk_job_exception FOREIGN KEY (exception_stack_id_) REFERENCES public.act_ge_bytearray(id_);


--
-- Name: act_id_membership act_fk_memb_group; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_id_membership
    ADD CONSTRAINT act_fk_memb_group FOREIGN KEY (group_id_) REFERENCES public.act_id_group(id_);


--
-- Name: act_id_membership act_fk_memb_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_id_membership
    ADD CONSTRAINT act_fk_memb_user FOREIGN KEY (user_id_) REFERENCES public.act_id_user(id_);


--
-- Name: act_ru_task act_fk_task_case_def; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_task
    ADD CONSTRAINT act_fk_task_case_def FOREIGN KEY (case_def_id_) REFERENCES public.act_re_case_def(id_);


--
-- Name: act_ru_task act_fk_task_case_exe; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_task
    ADD CONSTRAINT act_fk_task_case_exe FOREIGN KEY (case_execution_id_) REFERENCES public.act_ru_case_execution(id_);


--
-- Name: act_ru_task act_fk_task_exe; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_task
    ADD CONSTRAINT act_fk_task_exe FOREIGN KEY (execution_id_) REFERENCES public.act_ru_execution(id_);


--
-- Name: act_ru_task act_fk_task_procdef; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_task
    ADD CONSTRAINT act_fk_task_procdef FOREIGN KEY (proc_def_id_) REFERENCES public.act_re_procdef(id_);


--
-- Name: act_ru_task act_fk_task_procinst; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_task
    ADD CONSTRAINT act_fk_task_procinst FOREIGN KEY (proc_inst_id_) REFERENCES public.act_ru_execution(id_);


--
-- Name: act_id_tenant_member act_fk_tenant_memb; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_id_tenant_member
    ADD CONSTRAINT act_fk_tenant_memb FOREIGN KEY (tenant_id_) REFERENCES public.act_id_tenant(id_);


--
-- Name: act_id_tenant_member act_fk_tenant_memb_group; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_id_tenant_member
    ADD CONSTRAINT act_fk_tenant_memb_group FOREIGN KEY (group_id_) REFERENCES public.act_id_group(id_);


--
-- Name: act_id_tenant_member act_fk_tenant_memb_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_id_tenant_member
    ADD CONSTRAINT act_fk_tenant_memb_user FOREIGN KEY (user_id_) REFERENCES public.act_id_user(id_);


--
-- Name: act_ru_identitylink act_fk_tskass_task; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_identitylink
    ADD CONSTRAINT act_fk_tskass_task FOREIGN KEY (task_id_) REFERENCES public.act_ru_task(id_);


--
-- Name: act_ru_variable act_fk_var_batch; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_variable
    ADD CONSTRAINT act_fk_var_batch FOREIGN KEY (batch_id_) REFERENCES public.act_ru_batch(id_);


--
-- Name: act_ru_variable act_fk_var_bytearray; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_variable
    ADD CONSTRAINT act_fk_var_bytearray FOREIGN KEY (bytearray_id_) REFERENCES public.act_ge_bytearray(id_);


--
-- Name: act_ru_variable act_fk_var_case_exe; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_variable
    ADD CONSTRAINT act_fk_var_case_exe FOREIGN KEY (case_execution_id_) REFERENCES public.act_ru_case_execution(id_);


--
-- Name: act_ru_variable act_fk_var_case_inst; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_variable
    ADD CONSTRAINT act_fk_var_case_inst FOREIGN KEY (case_inst_id_) REFERENCES public.act_ru_case_execution(id_);


--
-- Name: act_ru_variable act_fk_var_exe; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_variable
    ADD CONSTRAINT act_fk_var_exe FOREIGN KEY (execution_id_) REFERENCES public.act_ru_execution(id_);


--
-- Name: act_ru_variable act_fk_var_procinst; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.act_ru_variable
    ADD CONSTRAINT act_fk_var_procinst FOREIGN KEY (proc_inst_id_) REFERENCES public.act_ru_execution(id_);


--
-- PostgreSQL database dump complete
--

\unrestrict ezzcOdxa8mm7vFG9h8DybI8uS6gemGUGAcX2el72fpjXV5uqzHvhbuVffxxjyd0

