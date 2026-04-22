import sys
import os
import asyncio
import pytest
from unittest.mock import MagicMock, patch

# Add project root to path so we can import modules
sys.path.append(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from control_layer.engine import ControlLayerEngine
from control_layer.analyzer import ArchitectureLayer

@pytest.fixture
def mock_hands():
    mock = MagicMock()
    # Mocking gateway client to avoid py4j failures during convert()
    mock._gateway_client = MagicMock()
    return mock

@pytest.fixture(autouse=True)
def patch_list_converter():
    with patch('py4j.java_collections.ListConverter.convert', side_effect=lambda *args, **kwargs: args[0] if isinstance(args[0], list) else args[1]):
        yield

@pytest.fixture
def control_layer(mock_hands):
    return ControlLayerEngine(mock_hands)

@pytest.mark.asyncio
async def test_atomic_routing(control_layer, mock_hands):
    """Test that a single SA actor creation is routed atomically to SA."""
    mock_hands.createSystemActor.return_value = "SUCCESS: Created Actor"
    
    result = await control_layer.execute_request("create_system_actor", {"name": "Pilot"})
    
    assert "SUCCESS" in result
    mock_hands.createSystemActor.assert_called_once_with("Pilot")

@pytest.mark.asyncio
async def test_batch_sa_routing(control_layer, mock_hands):
    """Test that a batch of SA commands is routed as a single executeBatchCalls."""
    mock_hands.executeBatchCalls.return_value = "SUCCESS: 2 ops"
    
    commands = [
        {"tool": "create_system_actor", "args": {"name": "Pilot"}},
        {"tool": "create_system_function", "args": {"name": "Navigate"}}
    ]
    
    result = await control_layer.execute_request("execute_batch", {"commands": commands})
    
    assert "SUCCESS" in result
    # Java method names are extracted from the Mapper
    mock_hands.executeBatchCalls.assert_called_once()
    args = mock_hands.executeBatchCalls.call_args[0]
    assert args[0] == ["createSystemActor", "createSystemFunction"]
    assert args[1] == [["Pilot"], ["Navigate"]]

@pytest.mark.asyncio
async def test_cross_layer_violation(control_layer):
    """Test that mixing SA and PA in a batch results in a planning error."""
    commands = [
        {"tool": "create_system_actor", "args": {"name": "Pilot"}}, # SA
        {"tool": "create_physical_component", "args": {"name": "Engine"}} # PA
    ]
    
    result = await control_layer.execute_request("execute_batch", {"commands": commands})
    
    assert "TRANSACTION FAILED" in result
    assert "CROSS-LAYER VIOLATION" in result

@pytest.mark.asyncio
async def test_validator_duplicate_prevention(control_layer):
    """Test that creating the same name twice in a batch is blocked by the validator."""
    commands = [
        {"tool": "create_system_actor", "args": {"name": "Pilot"}},
        {"tool": "create_system_actor", "args": {"name": "Pilot"}}
    ]
    
    result = await control_layer.execute_request("execute_batch", {"commands": commands})
    
    assert "TRANSACTION FAILED" in result
    assert "DUPLICATE OPERATION" in result

@pytest.mark.asyncio
async def test_batch_size_limit(control_layer):
    """Test that batches exceeding MAX_BATCH_SIZE are blocked."""
    commands = [{"tool": "create_system_actor", "args": {"name": f"Actor{i}"}} for i in range(101)]
    
    result = await control_layer.execute_request("execute_batch", {"commands": commands})
    
    assert "TRANSACTION FAILED" in result
    assert "BATCH SIZE EXCEEDED" in result
