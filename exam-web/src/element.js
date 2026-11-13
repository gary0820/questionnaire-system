/**
 * Element UI 按需引入。
 *
 * <p>element-ui 的入口是无 module 字段的 1.2 MB CommonJS 全量包，直接
 * `Vue.use(ElementUI)` 会把表格、级联、日期选择等本系统完全没用的组件一起
 * 打进 vendor。旧电脑 CPU 和内存都紧张，首屏多解析几百 KB JS 的体感就是
 * 「点了要等很久」。这里只注册答卷端和共享题型渲染器实际用到的组件。
 *
 * <p>新增 `<el-xxx>` 时必须同时在下方补组件 import、components 数组和样式，
 * 否则 Vue 会把它当未知标签原样输出，页面不报错但组件行为全部丢失。
 */
import Vue from 'vue'

import Alert from 'element-ui/lib/alert'
import Button from 'element-ui/lib/button'
import Card from 'element-ui/lib/card'
import Checkbox from 'element-ui/lib/checkbox'
import CheckboxGroup from 'element-ui/lib/checkbox-group'
import Dialog from 'element-ui/lib/dialog'
import Empty from 'element-ui/lib/empty'
import Form from 'element-ui/lib/form'
import FormItem from 'element-ui/lib/form-item'
import Input from 'element-ui/lib/input'
import Radio from 'element-ui/lib/radio'
import RadioGroup from 'element-ui/lib/radio-group'

// Message / MessageBox / Loading 是服务或指令，不属于模板组件。
import Message from 'element-ui/lib/message'
import MessageBox from 'element-ui/lib/message-box'
import Loading from 'element-ui/lib/loading'

// base.css 已包含图标字体的全部内容，不要再单独引 icon.css，否则会重复打包字体。
import 'element-ui/lib/theme-chalk/base.css'
import 'element-ui/lib/theme-chalk/alert.css'
import 'element-ui/lib/theme-chalk/button.css'
import 'element-ui/lib/theme-chalk/card.css'
import 'element-ui/lib/theme-chalk/checkbox.css'
import 'element-ui/lib/theme-chalk/checkbox-group.css'
import 'element-ui/lib/theme-chalk/dialog.css'
import 'element-ui/lib/theme-chalk/empty.css'
import 'element-ui/lib/theme-chalk/form.css'
import 'element-ui/lib/theme-chalk/input.css'
import 'element-ui/lib/theme-chalk/radio.css'
import 'element-ui/lib/theme-chalk/radio-group.css'
import 'element-ui/lib/theme-chalk/message.css'
import 'element-ui/lib/theme-chalk/message-box.css'
import 'element-ui/lib/theme-chalk/loading.css'

const components = [
  Alert,
  Button,
  Card,
  Checkbox,
  CheckboxGroup,
  Dialog,
  Empty,
  Form,
  FormItem,
  Input,
  Radio,
  RadioGroup
]

components.forEach(function (component) {
  Vue.component(component.name, component)
})

// 全量安装时由 ElementUI.install 挂载这些服务；按需引入后必须自己补。
Vue.prototype.$message = Message
Vue.prototype.$msgbox = MessageBox
Vue.prototype.$alert = MessageBox.alert
Vue.prototype.$confirm = MessageBox.confirm
Vue.prototype.$prompt = MessageBox.prompt
Vue.prototype.$ELEMENT = { size: '', zIndex: 2000 }

Vue.use(Loading)
