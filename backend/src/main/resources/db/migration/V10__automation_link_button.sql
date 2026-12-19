-- Link button configuration stays in flow_nodes.config; existing nodes/data are retained.
ALTER TABLE public.flow_nodes DROP CONSTRAINT flow_nodes_node_type_check;
ALTER TABLE public.flow_nodes ADD CONSTRAINT flow_nodes_node_type_check CHECK(node_type IN (
 'start','send_buttons','send_list','send_message','send_media','send_link_button',
 'collect_input','condition','set_tag','handoff','http_fetch','end'
));
