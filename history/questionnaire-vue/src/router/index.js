import Vue from 'vue'
import VueRouter from 'vue-router'
import Login from '../views/Login.vue'
import Test11 from '../views/Test11.vue'
import Test12 from '../views/Test12.vue'
import Test21 from '../views/Test21.vue'
import Test22 from '../views/Test22.vue'
import Test31 from '../views/Test31.vue'
import Test32 from '../views/Test32.vue'
import Test33 from '../views/Test33.vue'
import Test34 from '../views/Test34.vue'
import Test41 from '../views/Test41.vue'
import Test42 from '../views/Test42.vue'
import Test43 from '../views/Test43.vue'
import Test44 from '../views/Test44.vue'
import Test51 from '../views/Test51.vue'
import Test61 from '../views/Test61.vue'
import Test71 from '../views/Test71.vue'
import Test72 from '../views/Test72.vue'
import Test73 from '../views/Test73.vue'
import Test74 from '../views/Test74.vue'
import Test75 from '../views/Test75.vue'
import Test76 from '../views/Test76.vue'



Vue.use(VueRouter)

const routes = [
  {
    path: '/',
    name: 'login',
    component: Login
  },
  {
    path: '/login',
    redirect: '/'
  },
  {
    path: '/test11',
    name: 'primary-chinese',
    component: Test11
  },
  {
    path: '/test12',
    name: 'primary-math',
    component: Test12
  },
  {
    path: '/test21',
    name: 'junior-chinese',
    component: Test21
  },
  {
    path: '/test22',
    name: 'junior-math',
    component: Test22
  },
  {
    path: '/test31',
    name: 'primary-teacher-chinese',
    component: Test31
  },
  {
    path: '/test32',
    name: 'primary-teacher-math',
    component: Test32
  },
  {
    path: '/test33',
    name: 'primary-teacher-english',
    component: Test33
  },
  {
    path: '/test34',
    name: 'primary-teacher-psych',
    component: Test34
  },
  {
    path: '/test41',
    name: 'junior-teacher-chinese',
    component: Test41
  },
  {
    path: '/test42',
    name: 'junior-teacher-math',
    component: Test42
  },
  {
    path: '/test43',
    name: 'junior-teacher-english',
    component: Test43
  },
  {
    path: '/test44',
    name: 'junior-teacher-psych',
    component: Test44
  },
  {
    path: '/test51',
    name: 'primary-principal-chinese',
    component: Test51
  },
  {
    path: '/test61',
    name: 'junior-principal-chinese',
    component: Test61
  },
  {
    path: '/test71',
    name: 'quality-balance-teaching-point',
    component: Test71
  },
  {
    path: '/test72',
    name: 'quality-balance-primary',
    component: Test72
  },
  {
    path: '/test73',
    name: 'quality-balance-junior',
    component: Test73
  },
  {
    path: '/test74',
    name: 'quality-balance-year-9',
    component: Test74
  },
  {
    path: '/test75',
    name: 'quality-balance-year-12',
    component: Test75
  },
  {
    path: '/test76',
    name: 'quality-balance-complete-high-school',
    component: Test76
  }
]

const router = new VueRouter({
  mode: 'hash',
  base: process.env.BASE_URL,
  routes
})

export default router
