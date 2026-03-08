import asyncio
import pytest
from unittest.mock import MagicMock, patch

# Import the tool calling logic from our server
from mcp_server import call_tool, __name__ as mcp_server_module

# Pytest fixture to mock the Py4J Gateway connection to Capella
@pytest.fixture
def mock_capella_hands():
    """
    Creates a fake Java gateway entry point (hands) so we can test the MCP Python server
    without actually having Capella running.
    """
    with patch('mcp_server.hands', new_callable=MagicMock) as mock_hands:
        
        # Define what the fake Java methods should return when the Python server calls them
        mock_hands.ping.return_value = "Pong from modular Capella Hands! 🎯"
        mock_hands.createLogicalComponent.return_value = "SUCCESS: Created Logical Component 'TestLC'."
        mock_hands.createPhysicalComponent.return_value = "SUCCESS: Created Physical Component 'TestPC'."
        mock_hands.openSession.return_value = "SUCCESS: Session opened for TestProject"
        mock_hands.createCapellaProject.return_value = "SUCCESS: Project 'TestProject' created."
        mock_hands.refreshOpenDiagrams.return_value = "SUCCESS: Refresh triggered."
        mock_hands.getModelInfo.return_value = "STATUS: Active session found: 12345"
        mock_hands.createLogicalArchitectureBlank.return_value = "SUCCESS: Created diagram 'My LAB'"
        mock_hands.createPhysicalArchitectureBlank.return_value = "SUCCESS: Created diagram 'My PAB'"
        mock_hands.createNodePC.return_value = "SUCCESS: Created Node PC 'My Node' on diagram 'My PAB' at root level."
        mock_hands.createBehaviourNodePC.return_value = "SUCCESS: Created Behaviour Node PC 'My Behav' inside 'My Node' and added to diagram 'My PAB'."
        
        yield mock_hands

# Pytest fixture to simulate a disconnected state
@pytest.fixture
def disconnected_capella_hands():
    with patch('mcp_server.hands', None):
        yield None

@pytest.mark.asyncio
async def test_ping_connected(mock_capella_hands):
    """Test the ping tool when connected to Java"""
    result = await call_tool("ping", {})
    
    assert len(result) == 1
    assert result[0].type == "text"
    assert "Pong" in result[0].text
    mock_capella_hands.ping.assert_called_once()

@pytest.mark.asyncio
async def test_create_logical_component(mock_capella_hands):
    """Test creating a logical component routes correctly to Java"""
    args = {"name": "TestLC"}
    result = await call_tool("create_logical_component", args)
    
    assert "SUCCESS" in result[0].text
    mock_capella_hands.createLogicalComponent.assert_called_once_with("TestLC")

@pytest.mark.asyncio
async def test_create_node_pc_root(mock_capella_hands):
    """Test creating a root level Node PC"""
    args = {
        "diagram_name": "My PAB",
        "name": "My Node"
    }
    result = await call_tool("create_node_pc", args)
    
    assert "SUCCESS" in result[0].text
    # mcp_server defaults parent_node_name to "" if omitted
    mock_capella_hands.createNodePC.assert_called_once_with("My PAB", "", "My Node")

@pytest.mark.asyncio
async def test_create_node_pc_nested(mock_capella_hands):
    """Test creating a nested Node PC"""
    args = {
        "diagram_name": "My PAB",
        "parent_node_name": "Parent Node",
        "name": "Child Node"
    }
    result = await call_tool("create_node_pc", args)
    
    assert "SUCCESS" in result[0].text
    mock_capella_hands.createNodePC.assert_called_once_with("My PAB", "Parent Node", "Child Node")

@pytest.mark.asyncio
async def test_create_behaviour_node_pc(mock_capella_hands):
    """Test creating a behaviour node PC"""
    args = {
        "diagram_name": "My PAB",
        "parent_node_name": "My Node",
        "name": "My Behav"
    }
    result = await call_tool("create_behaviour_node_pc", args)
    
    assert "SUCCESS" in result[0].text
    mock_capella_hands.createBehaviourNodePC.assert_called_once_with("My PAB", "My Node", "My Behav")

@pytest.mark.asyncio
async def test_disconnected_error(disconnected_capella_hands):
    """Test that trying to use a tool while disconnected returns a friendly error"""
    result = await call_tool("create_logical_component", {"name": "Test"})
    
    assert "ERROR: Not connected to Capella" in result[0].text

import asyncio
import pytest
from unittest.mock import MagicMock, patch

# Import the tool calling logic from our server
from mcp_server import call_tool, __name__ as mcp_server_module

# Pytest fixture to mock the Py4J Gateway connection to Capella
@pytest.fixture
def mock_capella_hands():
    """
    Creates a fake Java gateway entry point (hands) so we can test the MCP Python server
    without actually having Capella running.
    """
    with patch('mcp_server.hands', new_callable=MagicMock) as mock_hands:
        
        # Define what the fake Java methods should return when the Python server calls them
        mock_hands.ping.return_value = "Pong from modular Capella Hands! 🎯"
        mock_hands.createLogicalComponent.return_value = "SUCCESS: Created Logical Component 'TestLC'."
        mock_hands.createPhysicalComponent.return_value = "SUCCESS: Created Physical Component 'TestPC'."
        mock_hands.openSession.return_value = "SUCCESS: Session opened for TestProject"
        mock_hands.createCapellaProject.return_value = "SUCCESS: Project 'TestProject' created."
        mock_hands.refreshOpenDiagrams.return_value = "SUCCESS: Refresh triggered."
        mock_hands.getModelInfo.return_value = "STATUS: Active session found: 12345"
        mock_hands.createLogicalArchitectureBlank.return_value = "SUCCESS: Created diagram 'My LAB'"
        mock_hands.createPhysicalArchitectureBlank.return_value = "SUCCESS: Created diagram 'My PAB'"
        mock_hands.createNodePC.return_value = "SUCCESS: Created Node PC 'My Node' on diagram 'My PAB' at root level."
        mock_hands.createBehaviourNodePC.return_value = "SUCCESS: Created Behaviour Node PC 'My Behav' inside 'My Node' and added to diagram 'My PAB'."
        
        yield mock_hands

# Pytest fixture to simulate a disconnected state
@pytest.fixture
def disconnected_capella_hands():
    with patch('mcp_server.hands', None):
        yield None

@pytest.mark.asyncio
async def test_ping_connected(mock_capella_hands):
    """Test the ping tool when connected to Java"""
    result = await call_tool("ping", {})
    
    assert len(result) == 1
    assert result[0].type == "text"
    assert "Pong" in result[0].text
    mock_capella_hands.ping.assert_called_once()

@pytest.mark.asyncio
async def test_create_logical_component(mock_capella_hands):
    """Test creating a logical component routes correctly to Java"""
    args = {"name": "TestLC"}
    result = await call_tool("create_logical_component", args)
    
    assert "SUCCESS" in result[0].text
    mock_capella_hands.createLogicalComponent.assert_called_once_with("TestLC")

@pytest.mark.asyncio
async def test_create_node_pc_root(mock_capella_hands):
    """Test creating a root level Node PC"""
    args = {
        "diagram_name": "My PAB",
        "name": "My Node"
    }
    result = await call_tool("create_node_pc", args)
    
    assert "SUCCESS" in result[0].text
    # mcp_server defaults parent_node_name to "" if omitted
    mock_capella_hands.createNodePC.assert_called_once_with("My PAB", "", "My Node")

@pytest.mark.asyncio
async def test_create_node_pc_nested(mock_capella_hands):
    """Test creating a nested Node PC"""
    args = {
        "diagram_name": "My PAB",
        "parent_node_name": "Parent Node",
        "name": "Child Node"
    }
    result = await call_tool("create_node_pc", args)
    
    assert "SUCCESS" in result[0].text
    mock_capella_hands.createNodePC.assert_called_once_with("My PAB", "Parent Node", "Child Node")

@pytest.mark.asyncio
async def test_create_behaviour_node_pc(mock_capella_hands):
    """Test creating a behaviour node PC"""
    args = {
        "diagram_name": "My PAB",
        "parent_node_name": "My Node",
        "name": "My Behav"
    }
    result = await call_tool("create_behaviour_node_pc", args)
    
    assert "SUCCESS" in result[0].text
    mock_capella_hands.createBehaviourNodePC.assert_called_once_with("My PAB", "My Node", "My Behav")

@pytest.mark.asyncio
async def test_disconnected_error(disconnected_capella_hands):
    """Test that trying to use a tool while disconnected returns a friendly error"""
    result = await call_tool("create_logical_component", {"name": "Test"})
    
    assert "ERROR: Not connected to Capella" in result[0].text

@pytest.mark.asyncio
async def test_unknown_tool(mock_capella_hands):
    """Test calling a tool that doesn't exist"""
    result = await call_tool("some_fake_tool", {})
    
    assert "Unknown tool" in result[0].text
@pytest.mark.asyncio
async def test_mock_testing_python_testbench():
    result = await call_tool("mock_testing_python_testbench", {})
    assert len(result) == 1
    assert result[0].type == "text"
    assert "SUCCESS" in result[0].text