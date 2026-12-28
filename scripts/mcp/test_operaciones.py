import json
import subprocess
import unittest
from unittest.mock import patch

import operaciones as ops


def solicitar(metodo, **params):
    return ops.responder({'jsonrpc': '2.0', 'id': 1, 'method': metodo, 'params': params})


class OperacionesTest(unittest.TestCase):
    def test_protocolo(self):
        self.assertIsNone(ops.responder({'jsonrpc': '2.0', 'method': 'notifications/initialized'}))
        init = solicitar('initialize', protocolVersion='2025-03-26')
        self.assertEqual(init['result']['protocolVersion'], '2025-03-26')
        lista = solicitar('tools/list')['result']['tools']
        self.assertEqual(len(lista), 8)
        self.assertTrue(all(t['annotations']['readOnlyHint'] for t in lista))

    @patch.object(ops, 'consultar')
    def test_rechaza_argumentos_y_sql(self, consulta):
        for args in ({'name': 'sql'}, {'name': 'consultar_estado_cajas', 'arguments': {'sucursal': 1}}):
            self.assertEqual(solicitar('tools/call', **args)['error']['code'], -32602)
        consulta.assert_not_called()

    def test_ambito(self):
        for nombre, (permiso, _, _) in ops.CONSULTAS.items():
            if nombre == 'consultar_migraciones_aplicadas':
                continue
            for valor in ('', '0', '-1', '1 OR true', str(2**63)):
                with self.assertRaises(ValueError):
                    ops.preparar(nombre, valor, '2')
                with self.assertRaises(ValueError):
                    ops.preparar(nombre, '1', valor)
            sql = ops.preparar(nombre, '11', '22')
            for fragmento in (permiso, 'a.id_usuario=11', 'a.id_sucursal=22', 'DENEGAR', 'ELSE NULL'):
                self.assertIn(fragmento, sql)

    @patch.dict(ops.os.environ, MCP_ID_USUARIO='11', MCP_ID_SUCURSAL='22')
    @patch.object(ops.subprocess, 'run')
    def test_denegado_vacio_y_fallo(self, run):
        def llamada():
            return solicitar('tools/call', name='consultar_estado_cajas')['result']
        run.return_value.stdout = '\n'
        self.assertTrue(llamada()['isError'])
        run.return_value.stdout = '[]'
        self.assertFalse(llamada()['isError'])
        self.assertIn('default_transaction_read_only=on', run.call_args.kwargs['env']['PGOPTIONS'])
        run.side_effect = subprocess.CalledProcessError(1, 'SQL_PRIVADO')
        error = llamada()
        self.assertTrue(error['isError'])
        self.assertNotIn('SQL_PRIVADO', json.dumps(error))


if __name__ == '__main__':
    unittest.main()
