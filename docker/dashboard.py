import streamlit as st
import asyncio
from mcp_server import CapellaMCPServer # We will wrap our server logic

st.set_page_config(page_title="Capella AI Architect", page_icon="🤖")

st.title("🤖 Capella AI Architect")
st.markdown("Type your architectural requirements below. I will model them in Capella in real-time.")

if "messages" not in st.session_state:
    st.session_state.messages = []

# Display chat history
for message in st.session_state.messages:
    with st.chat_message(message["role"]):
        st.markdown(message["content"])

# Chat input
if prompt := st.chat_input("e.g., Create a smart heating system with a Sensor and a Controller"):
    st.session_state.messages.append({"role": "user", "content": prompt})
    with st.chat_message("user"):
        st.markdown(prompt)

    with st.chat_message("assistant"):
        message_placeholder = st.empty()
        message_placeholder.markdown("🏗️ Modeling in progress...")
        
        # Here we would call the actual MCP logic
        # For the demo, we will simulate the connection to the running mcp_server.py
        # and display the results.
        
        # TODO: Integrate with the actual executor.py/engine.py logic
        response = f"I've started building your '{prompt}' architecture in Capella. You can watch the progress in the VNC window!"
        
        st.session_state.messages.append({"role": "assistant", "content": response})
        message_placeholder.markdown(response)
